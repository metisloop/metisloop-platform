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
import metisloop.workflow.controller.ext.buildController
import metisloop.workflow.controller.startControllerRequest
import metisloop.workflow.domain.lambda
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.graph.builder.FluentWorkflowBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.testEvent
import test.metisloop.workflow.flows.testInput

/**
 * Tests that a nested whileTrue loop inside a route works correctly.
 *
 * This is the pattern needed for the interview session flow where we have: route
 * (input.hasSendMessage): step -> SendMessage whileTrue (has pending personas): step ->
 * GenerateNextPersonaResponse
 */
class RouteNestedLoopTest : VerticleTestCase() {

    private val workflowId = "route-nested-loop-test"
    private val runId = "route-nested-loop-run"
    private val executionId = "route-nested-loop-123"
    private val eventAddress = "route.nested.loop.event.address"

    // Test counters
    private val initCounter = AtomicInteger(0)
    private val beforeRouteCounter = AtomicInteger(0)
    private val routeEntryCounter = AtomicInteger(0)
    private val nestedLoopCounter = AtomicInteger(0)
    private val afterRouteCounter = AtomicInteger(0)
    private val finishCounter = AtomicInteger(0)

    // Test flags
    private val routeExecuted = AtomicBoolean(false)
    private val nestedLoopExecuted = AtomicBoolean(false)
    private val finishExecuted = AtomicBoolean(false)

    val ctrContext =
        ControllerContext.create(
            workflowName = workflowId,
            runId = runId,
            workflowId = executionId,
            eventAddress = eventAddress,
            domain = createDomain(),
        )

    override fun createVerticle(context: VertxTestContext): BaseVerticle {
        val workflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("init") { initializeTestWorkflow() }
                .step("before-route") {
                    lambda<TestAggregate, TestEvent> { _ ->
                        beforeRouteCounter.incrementAndGet()
                        listOf(testEvent {})
                    }
                }
                .route({ true }) { route ->
                    route
                        .step("route-entry") {
                            lambda<TestAggregate, TestEvent> { _ ->
                                routeEntryCounter.incrementAndGet()
                                routeExecuted.set(true)
                                listOf(testEvent {})
                            }
                        }
                        .whileTrue({ nestedLoopCounter.get() < 3 }) { loop ->
                            loop.step("nested-loop-step") {
                                lambda<TestAggregate, TestEvent> { _ ->
                                    nestedLoopCounter.incrementAndGet()
                                    nestedLoopExecuted.set(true)
                                    listOf(testEvent {})
                                }
                            }
                        }
                        .step("after-nested-loop") {
                            lambda<TestAggregate, TestEvent> { _ ->
                                afterRouteCounter.incrementAndGet()
                                listOf(testEvent {})
                            }
                        }
                }
                .step("convergence-step") {
                    lambda<TestAggregate, TestEvent> { _ -> listOf(testEvent {}) }
                }
                .finish("route-nested-loop-completed") {
                    lambda<TestAggregate, TestEvent> { _ ->
                        finishCounter.incrementAndGet()
                        finishExecuted.set(true)
                        listOf(testEvent {})
                    }
                }
                .build()

        return workflow.buildController(ctrContext)
    }

    @Test
    fun testNestedLoopInsideRoute(vertx: Vertx, testCtx: VertxTestContext) {
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                startControllerRequest { this.input = testInput {}.pack() },
            )

        assertWithRetry(10.seconds) {
            // Verify route was executed
            assertTrue(routeExecuted.get(), "Route should have been executed")

            // Verify nested loop was executed
            assertTrue(nestedLoopExecuted.get(), "Nested loop inside route should have executed")

            // Verify nested loop ran exactly 3 times
            assertEquals(3, nestedLoopCounter.get(), "Nested loop should have executed 3 times")

            // Verify finish was executed (workflow completed)
            assertTrue(finishExecuted.get(), "Workflow should have completed")

            // Verify step counts
            assertEquals(1, initCounter.get(), "Init should execute once")
            assertEquals(1, beforeRouteCounter.get(), "Before route should execute once")
            assertEquals(1, routeEntryCounter.get(), "Route entry should execute once")
            assertEquals(
                1,
                afterRouteCounter.get(),
                "After nested loop should execute once (after loop exits)",
            )
            assertEquals(1, finishCounter.get(), "Finish should execute once")
        }

        testCtx.completeNow()
    }

    private fun initializeTestWorkflow() =
        object : StartNodeVerticle<TestInput, TestEvent>() {
            override fun onStart(input: TestInput): List<TestEvent> {
                initCounter.incrementAndGet()
                return listOf(testEvent {})
            }
        }
}
