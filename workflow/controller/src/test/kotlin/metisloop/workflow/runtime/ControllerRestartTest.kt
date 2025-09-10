package metisloop.workflow.runtime

import io.vertx.core.DeploymentOptions
import io.vertx.core.Vertx
import io.vertx.junit5.VertxExtension
import io.vertx.junit5.VertxTestContext
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit
import metisloop.shared.proto.ext.pack
import metisloop.workflow.controller.ControllerContext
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
 * Integration test to reproduce the issue where starting a controller twice in succession
 * causes the second run to hang at deployAll() in ControllerVerticle.kt:71
 */
@ExtendWith(VertxExtension::class)
class ControllerRestartTest {

    private val workflowId = "controller-restart-test"
    private val runId = "restart-run"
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
    fun `test controller can be started stopped and restarted without hanging`(vertx: Vertx, testCtx: VertxTestContext) {
        // Reset counters before test
        startCounter.set(0)
        processCounter.set(0) 
        completeCounter.set(0)

        val workflow = createWorkflow()

        // First controller execution
        val firstExecutionId = "${workflowId}-execution-1"
        val firstContext = ControllerContext.create(
            workflowName = workflowId,
            runId = runId,
            workflowId = firstExecutionId,
            eventAddress = eventAddress,
            codec = createDomain()
        )

        val firstController = workflow.buildController(firstContext)

        vertx.deployVerticle(firstController, DeploymentOptions()).onComplete { deployResult1 ->
            if (deployResult1.succeeded()) {
                // Start first workflow
                vertx.eventBus().send(
                    firstContext.controllerAddress,
                    startControllerRequest { this.input = testInput {}.pack() }
                )

                // Wait for first workflow to complete
                assertWithRetry(10.seconds) {
                    assertTrue(startCounter.get() >= 1, "First run: Start should execute")
                    assertTrue(processCounter.get() >= 1, "First run: Process should execute") 
                    assertTrue(completeCounter.get() >= 1, "First run: Complete should execute")
                }

                // Wait a bit more to ensure cleanup happens
                Thread.sleep(2000)

                // Second controller execution with different execution ID
                val secondExecutionId = "${workflowId}-execution-2" 
                val secondContext = ControllerContext.create(
                    workflowName = workflowId,
                    runId = runId,
                    workflowId = secondExecutionId,
                    eventAddress = eventAddress,
                    codec = createDomain()
                )

                val secondController = workflow.buildController(secondContext)

                // This is where the hang should occur if the bug exists
                vertx.deployVerticle(secondController, DeploymentOptions()).onComplete { deployResult2 ->
                    if (deployResult2.succeeded()) {
                        // Start second workflow
                        vertx.eventBus().send(
                            secondContext.controllerAddress,
                            startControllerRequest { this.input = testInput {}.pack() }
                        )

                        // Wait for second workflow to complete
                        try {
                            assertWithRetry(10.seconds) {
                                assertTrue(startCounter.get() == 2, "Second run: Start should execute (total 2)")
                                assertTrue(processCounter.get() == 2, "Second run: Process should execute (total 2)")
                                assertTrue(completeCounter.get() == 2, "Second run: Complete should execute (total 2)")
                            }
                            testCtx.completeNow()
                        } catch (e: Exception) {
                            testCtx.failNow(e)
                        }
                    } else {
                        testCtx.failNow("Failed to deploy second controller: ${deployResult2.cause()}")
                    }
                }
            } else {
                testCtx.failNow("Failed to deploy first controller: ${deployResult1.cause()}")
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