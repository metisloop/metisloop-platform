package metisloop.workflow.runtime

import io.vertx.core.Vertx
import io.vertx.junit5.VertxExtension
import io.vertx.junit5.VertxTestContext
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit
import kotlinx.coroutines.runBlocking
import metisloop.shared.lib.ext.pack
import metisloop.shared.lib.verticle.VerticleDeployer
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.createControllerAddress
import metisloop.workflow.controller.ext.buildController
import metisloop.workflow.controller.startControllerRequest
import metisloop.workflow.domain.lambda
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.graph.WorkflowGraph
import metisloop.workflow.graph.builder.FluentWorkflowBuilder
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.testEvent
import test.metisloop.workflow.flows.testInput

/**
 * Integration test to reproduce the issue where starting a controller twice in succession causes
 * the second run to hang at deployAll() in ControllerVerticle.kt:71
 */
@ExtendWith(VertxExtension::class)
class ControllerRestartTest {

    private val workflowId = "controller-restart-test"
    private val eventAddress = "controller.restart.event.address"

    // Counters to track execution across both runs
    private val startCounter = AtomicInteger(0)
    private val processCounter = AtomicInteger(0)
    private val completeCounter = AtomicInteger(0)

    private fun createWorkflow(): WorkflowGraph<TestInput, TestAggregate, TestEvent> {
        return FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
            .start("init") {
                object : StartNodeVerticle<TestInput, TestEvent>() {
                    override fun onStart(input: TestInput): List<TestEvent> {
                        startCounter.incrementAndGet()
                        return listOf(testEvent {})
                    }
                }
            }
            .step("process") {
                lambda<TestAggregate, TestEvent> {
                    processCounter.incrementAndGet()
                    listOf(testEvent {})
                }
            }
            .finish("complete") {
                lambda<TestAggregate, TestEvent> {
                    completeCounter.incrementAndGet()
                    listOf(testEvent {})
                }
            }
            .build()
    }

    @Test
    fun `test controller can be started stopped and restarted without hanging`(
        vertx: Vertx,
        testCtx: VertxTestContext,
    ) {
        // Reset counters before test
        startCounter.set(0)
        processCounter.set(0)
        completeCounter.set(0)

        val workflow = createWorkflow()

        // First controller execution - using same pattern as FlowCommandVerticle
        val firstRunId = UUID.randomUUID().toString()
        val firstExecutionId = "${workflowId}-execution-1"
        val firstContext =
            ControllerContext.create(
                workflowId = firstExecutionId,
                runId = firstRunId,
                workflowName = workflowId,
                eventAddress = eventAddress,
                domain = createDomain(),
            )

        val firstController = workflow.buildController(firstContext)
        val firstControllerAddress = createControllerAddress(firstRunId)

        // Deploy using VerticleDeployer pattern like FlowCommandVerticle
        runBlocking {
            val firstDeployment =
                VerticleDeployer(vertx).apply { addWorker { firstController } }.deployAll()

            val deploymentId = firstDeployment.deployedIds().first()
            println(
                "First controller deployed with ID: $deploymentId at address: $firstControllerAddress"
            )

            // Start first workflow
            vertx
                .eventBus()
                .send(
                    firstControllerAddress,
                    startControllerRequest { this.input = testInput {}.pack() },
                )

            // Wait for first workflow to complete
            assertWithRetry(10.seconds) {
                assertTrue(startCounter.get() >= 1, "First run: Start should execute")
                assertTrue(processCounter.get() >= 1, "First run: Process should execute")
                assertTrue(completeCounter.get() >= 1, "First run: Complete should execute")
            }

            // Wait for cleanup to happen
            Thread.sleep(2000)

            // Second controller execution with different IDs
            val secondRunId = UUID.randomUUID().toString()
            val secondExecutionId = "${workflowId}-execution-2"
            val secondContext =
                ControllerContext.create(
                    workflowId = secondExecutionId,
                    runId = secondRunId,
                    workflowName = workflowId,
                    eventAddress = eventAddress,
                    domain = createDomain(),
                )

            val secondController = workflow.buildController(secondContext)
            val secondControllerAddress = createControllerAddress(secondRunId)

            try {
                // This should hang at deployment.deployAll() inside ControllerVerticle.onStarted()
                // if the bug exists
                println("About to deploy second controller - this is where hang might occur...")
                val secondDeployment =
                    VerticleDeployer(vertx).apply { addWorker { secondController } }.deployAll()

                val secondDeploymentId = secondDeployment.deployedIds().first()
                println(
                    "Second controller deployed with ID: $secondDeploymentId at address: $secondControllerAddress"
                )

                // Start second workflow
                vertx
                    .eventBus()
                    .send(
                        secondControllerAddress,
                        startControllerRequest { this.input = testInput {}.pack() },
                    )

                // Wait for second workflow to complete
                assertWithRetry(10.seconds) {
                    assertTrue(
                        startCounter.get() == 2,
                        "Second run: Start should execute (total 2)",
                    )
                    assertTrue(
                        processCounter.get() == 2,
                        "Second run: Process should execute (total 2)",
                    )
                    assertTrue(
                        completeCounter.get() == 2,
                        "Second run: Complete should execute (total 2)",
                    )
                }

                testCtx.completeNow()
            } catch (e: Exception) {
                println("Second controller deployment failed or hung: ${e.message}")
                testCtx.failNow(e)
            }
        }
    }

    private fun assertWithRetry(timeout: Duration, action: () -> Unit) {
        val startTime = System.currentTimeMillis()
        val timeoutMillis = timeout.toLong(DurationUnit.MILLISECONDS)
        var lastErrorMessage: String? = null
        while (System.currentTimeMillis() - startTime < timeoutMillis) {
            try {
                action()
                return // Exit if no exception is thrown
            } catch (e: AssertionError) {
                lastErrorMessage = e.message
                Thread.sleep(100)
            }
        }
        throw IllegalStateException(
            "Action did not succeed within the timeout of $timeout : $lastErrorMessage"
        )
    }
}
