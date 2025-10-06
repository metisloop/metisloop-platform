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
 * Test case to verify that routes inside nested loops fire on EACH iteration of the loop.
 *
 * This test specifically addresses the scenario in ScenarioRunnerFlowBuilder where:
 * ```
 * whileTrue({ it.isCurrentObjectiveRunning() }) { processLoop ->
 *     processLoop.step("process-current-objective") { ... }
 *     processLoop.route({ it.isObjectiveStepCompleted() }) { route ->
 *         route.step("generate-persona-objective-step-thinking") { ... }
 *     }
 * }
 * ```
 *
 * EXPECTED BEHAVIOR:
 * - If the nested loop runs N times
 * - And the route condition is true on all N iterations
 * - Then the route's steps should execute N times
 *
 * ACTUAL BEHAVIOR (BUG):
 * - The route only executes on the first iteration
 * - On subsequent iterations, the route condition is checked but the route steps don't execute
 * - This is because pendingRouteEndNodes are cleared after first convergence
 */
class NestedLoopRouteIterationTest : VerticleTestCase() {

    private val workflowId = "nested-loop-route-iteration-test"
    private val runId = "nested-loop-route-run"
    private val executionId = "nested-loop-route-123"
    private val eventAddress = "nested.loop.route.event.address"

    // Test counters
    private val initCounter = AtomicInteger(0)
    private val outerLoopCounter = AtomicInteger(0)
    private val innerLoopStepCounter = AtomicInteger(0)
    private val routeStepCounter = AtomicInteger(0)
    private val finishCounter = AtomicInteger(0)

    // Test flags
    private val initExecuted = AtomicBoolean(false)
    private val innerLoopStepExecuted = AtomicBoolean(false)
    private val routeStepExecuted = AtomicBoolean(false)
    private val finishExecuted = AtomicBoolean(false)

    // Configuration: outer loop runs 2 times, inner loop runs 3 times each
    private val totalOuterIterations = 2
    private val totalInnerIterations = 3

    val ctrContext =
        ControllerContext.create(
            workflowName = workflowId,
            runId = runId,
            workflowId = executionId,
            eventAddress = eventAddress,
            domain = createDomain(),
        )

    override fun createVerticle(context: VertxTestContext): BaseVerticle {
        // Create workflow with nested loop containing a route
        // This mirrors the ScenarioRunnerFlowBuilder pattern
        val workflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("init") { initializeTestWorkflow() }
                .whileTrue({ outerLoopCounter.get() < totalOuterIterations }) { outerLoop ->
                    outerLoop
                        .step("start-outer-iteration") {
                            lambda<TestAggregate, TestEvent> { _ ->
                                outerLoopCounter.incrementAndGet()
                                listOf(testEvent {})
                            }
                        }
                        // NESTED LOOP - this is the key part of the test
                        .whileTrue({ innerLoopStepCounter.get() < totalInnerIterations }) {
                            innerLoop ->
                            innerLoop
                                .step("process-current-objective") {
                                    lambda<TestAggregate, TestEvent> { _ ->
                                        innerLoopStepCounter.incrementAndGet()
                                        innerLoopStepExecuted.set(true)
                                        listOf(testEvent {})
                                    }
                                }
                                // ROUTE INSIDE NESTED LOOP - should fire on EACH iteration
                                .route({
                                    // Condition: true after first step (should be true on ALL
                                    // iterations)
                                    innerLoopStepCounter.get() >= 1
                                }) { route ->
                                    route.step("generate-persona-objective-step-thinking") {
                                        lambda<TestAggregate, TestEvent> { _ ->
                                            routeStepCounter.incrementAndGet()
                                            routeStepExecuted.set(true)
                                            listOf(testEvent {})
                                        }
                                    }
                                }
                        }
                        .step("reset-inner-counter") {
                            lambda<TestAggregate, TestEvent> { _ ->
                                // Reset counter for next outer iteration
                                innerLoopStepCounter.set(0)
                                listOf(testEvent {})
                            }
                        }
                }
                .finish("workflow-completed") {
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
    fun testRouteInsideNestedLoopFiresOnEachIteration(vertx: Vertx, testCtx: VertxTestContext) {
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                startControllerRequest { this.input = testInput {}.pack() },
            )

        assertWithRetry(10.seconds) {
            // Verify workflow completed
            assertTrue(finishExecuted.get(), "Workflow should have completed")
            assertEquals(1, finishCounter.get(), "Finish should execute exactly once")

            // Verify init executed once
            assertTrue(initExecuted.get(), "Init should execute")
            assertEquals(1, initCounter.get(), "Init should execute exactly once")

            // Verify outer loop ran correct number of times
            assertEquals(
                totalOuterIterations,
                outerLoopCounter.get(),
                "Outer loop should run $totalOuterIterations times",
            )

            // Verify inner loop step executed
            assertTrue(innerLoopStepExecuted.get(), "Inner loop step should execute")

            // Verify route step executed
            assertTrue(routeStepExecuted.get(), "Route step should execute at least once")

            // CRITICAL ASSERTION - This will FAIL and demonstrate the bug
            // Expected: route should fire on each inner loop iteration across all outer iterations
            // Total expected: totalOuterIterations * totalInnerIterations = 2 * 3 = 6
            val expectedRouteExecutions = totalOuterIterations * totalInnerIterations
            assertEquals(
                expectedRouteExecutions,
                routeStepCounter.get(),
                """
                ROUTE BUG DETECTED:
                Route inside nested loop should fire on EACH iteration.
                Expected: $expectedRouteExecutions executions (outer: $totalOuterIterations × inner: $totalInnerIterations)
                Actual: ${routeStepCounter.get()} executions
                
                This demonstrates that the route only fires once per outer iteration instead of 
                on each inner loop iteration when the condition is true.
                """
                    .trimIndent(),
            )
        }

        testCtx.completeNow()
    }

    private fun initializeTestWorkflow() =
        object : StartNodeVerticle<TestInput, TestEvent>() {
            override fun onStart(input: TestInput): List<TestEvent> {
                initCounter.incrementAndGet()
                initExecuted.set(true)
                return listOf(testEvent {})
            }
        }
}
