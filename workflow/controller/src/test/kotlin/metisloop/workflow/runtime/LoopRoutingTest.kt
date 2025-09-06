package metisloop.workflow.runtime

import io.vertx.core.Vertx
import io.vertx.junit5.VertxTestContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import metisloop.shared.lib.ext.pack
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.test.VerticleTestCase
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.startControllerRequest
import metisloop.workflow.graph.SimpleServiceProvider
import metisloop.workflow.graph.buildWorkflow
import metisloop.workflow.graph.lambda
import metisloop.workflow.graph.toController
import metisloop.workflow.graph.verticle.StartNodeVerticle
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.testEvent
import test.metisloop.workflow.flows.testInput

class LoopRoutingTest : VerticleTestCase() {

    private val workflowId = "loop-test"
    private val runId = "loop-run-test"
    private val executionId = "loop-123"
    private val eventAddress = "loop.event.address"

    // Test counters to track execution
    private val initCounter = AtomicInteger(0)
    private val stepBeforeRoutingCounter = AtomicInteger(0)
    private val screenshotRouteCounter = AtomicInteger(0)
    private val shutdownCounter = AtomicInteger(0)

    // Test flags
    private val stepBeforeRoutingExecuted = AtomicBoolean(false)
    private val screenshotRouteExecuted = AtomicBoolean(false)
    private val shutdownExecuted = AtomicBoolean(false)

    val ctrContext =
        ControllerContext.create(
            workflowName = workflowId,
            runId = runId,
            workflowId = executionId,
            eventAddress = eventAddress,
            codec = createDomain(),
            serviceProvider = SimpleServiceProvider(),
        )

    override fun createVerticle(context: VertxTestContext): BaseVerticle {
        // Create identical workflow structure to DesignTaskFlowBuilder
        val workflow =
            buildWorkflow<TestInput, TestAggregate, TestEvent>()
                .start("init") { initializeTestWorkflow() }
                .step("init-browser-agent") {
                    lambda<TestAggregate, TestEvent> { context ->
                        initCounter.incrementAndGet()
                        listOf(testEvent {})
                    }
                }
                .loop({ stepBeforeRoutingCounter.get() >= 3 }) { loop ->
                    loop
                        .step("step-browser-agent") {
                            lambda<TestAggregate, TestEvent> { context ->
                                stepBeforeRoutingCounter.incrementAndGet()
                                stepBeforeRoutingExecuted.set(true)
                                listOf(testEvent {})
                            }
                        }
                        .route({ stepBeforeRoutingCounter.get() >= 1 }) { route
                            -> // hasScreenshot equivalent
                            route
                                .step("analyse-screenshot") {
                                    lambda<TestAggregate, TestEvent> { context ->
                                        screenshotRouteCounter.incrementAndGet()
                                        screenshotRouteExecuted.set(true)
                                        listOf(testEvent {})
                                    }
                                }
                                .step("update-screenshot") {
                                    lambda<TestAggregate, TestEvent> { context ->
                                        listOf(testEvent {})
                                    }
                                }
                        }
                }
                .step("shutdown-browser-agent") {
                    lambda<TestAggregate, TestEvent> { context ->
                        shutdownCounter.incrementAndGet()
                        shutdownExecuted.set(true)
                        listOf(testEvent {})
                    }
                }
                .finish("loop-routing-completed") {
                    lambda<TestAggregate, TestEvent> { context -> listOf(testEvent {}) }
                }
                .build()

        return workflow.toController(ctrContext)
    }

    @Test
    fun testRoutingInsideLoop(vertx: Vertx, testCtx: VertxTestContext) {
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                startControllerRequest { this.input = testInput {}.pack() },
            )

        assertWithRetry(10.seconds) {
            // Verify that the step before routing was executed
            assertTrue(
                stepBeforeRoutingExecuted.get(),
                "Step before routing (step-browser-agent) should have been executed",
            )

            // Verify the routing logic worked correctly
            assertTrue(screenshotRouteExecuted.get(), "Screenshot route should have executed")

            // Verify the shutdown step was executed (workflow continued after loop)
            assertTrue(
                shutdownExecuted.get(),
                "Shutdown step should have been executed after loop completion",
            )

            // Verify execution counts
            assertTrue(initCounter.get() >= 1, "Init step should have executed at least once")
            assertTrue(
                stepBeforeRoutingCounter.get() >= 1,
                "Step before routing should have executed at least once",
            )
            assertTrue(
                shutdownCounter.get() >= 1,
                "Shutdown step should have executed at least once",
            )
        }

        testCtx.completeNow()
    }

    private fun initializeTestWorkflow() =
        object : StartNodeVerticle<TestInput, TestEvent>() {
            override fun onStart(input: TestInput): List<TestEvent> = listOf(testEvent {})
        }
}
