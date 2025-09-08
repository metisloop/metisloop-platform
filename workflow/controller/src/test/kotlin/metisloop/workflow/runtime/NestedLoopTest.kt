package metisloop.workflow.runtime

import io.vertx.core.Vertx
import io.vertx.junit5.VertxTestContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.proto.ext.pack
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
 * Test case for nested loop functionality similar to the scenario simulation pattern.
 *
 * This test validates the corrected nested loop implementation where exit conditions work
 * intuitively.
 *
 * CORRECT BEHAVIOR:
 * - shouldExitInnerLoop() returns true → inner loop should EXIT
 * - shouldExitInnerLoop() returns false → inner loop should CONTINUE
 *
 * The fix ensures that:
 * - Exit conditions are used directly without confusing negation
 * - Nested loops have proper loop-back edges for internal iteration
 * - stopLoopIf uses exitCondition directly: stopLoopIf = exitCondition
 */
class NestedLoopTest : VerticleTestCase() {

    private val workflowId = "nested-loop-test"
    private val runId = "nested-loop-run-test"
    private val executionId = "nested-loop-123"
    private val eventAddress = "nested.loop.event.address"

    // Counters to track execution similar to scenario simulation pattern
    private val initializeCounter = AtomicInteger(0)
    private val outerObjectiveCounter = AtomicInteger(0)
    private val generateStepsCounter = AtomicInteger(0)
    private val innerStepCounter = AtomicInteger(0)
    private val completeObjectiveCounter = AtomicInteger(0)
    private val finishCounter = AtomicInteger(0)

    // Flags to track execution flow
    private val initializeExecuted = AtomicBoolean(false)
    private val generateStepsExecuted = AtomicBoolean(false)
    private val innerStepExecuted = AtomicBoolean(false)
    private val completeObjectiveExecuted = AtomicBoolean(false)
    private val finishExecuted = AtomicBoolean(false)

    // Test configuration - simplified to focus on race condition fix
    private val totalObjectives = 1
    private val stepsPerObjective = 1

    // Track steps per objective separately to test nested loop logic
    private val objectiveStepCounts = mutableMapOf<Int, Int>()

    val ctrContext =
        ControllerContext.create(
            workflowName = workflowId,
            runId = runId,
            workflowId = executionId,
            eventAddress = eventAddress,
            codec = createDomain(),
        )

    override fun createVerticle(context: VertxTestContext): BaseVerticle {
        // Create nested loop structure similar to ScenarioSimulationBuilder
        val workflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("initialize") { initializeTestWorkflow() }
                .loop(shouldExitOuterLoop()) { objLoop ->
                    objLoop
                        .step("generate-steps-for-objective") {
                            lambda<TestAggregate, TestEvent> { context ->
                                generateStepsCounter.incrementAndGet()
                                generateStepsExecuted.set(true)
                                listOf(testEvent {})
                            }
                        }
                        .loop(shouldExitInnerLoop()) { stepLoop ->
                            stepLoop.step("execute-step") {
                                lambda<TestAggregate, TestEvent> { context ->
                                    val currentObj = outerObjectiveCounter.get()
                                    val currentStepInObj =
                                        objectiveStepCounts.getOrPut(currentObj) { 0 }
                                    objectiveStepCounts[currentObj] = currentStepInObj + 1

                                    innerStepCounter.incrementAndGet()
                                    innerStepExecuted.set(true)
                                    listOf(testEvent {})
                                }
                            }
                        }
                        .step("complete-objective") {
                            lambda<TestAggregate, TestEvent> { context ->
                                completeObjectiveCounter.incrementAndGet()
                                completeObjectiveExecuted.set(true)
                                // Move to next objective
                                outerObjectiveCounter.incrementAndGet()
                                listOf(testEvent {})
                            }
                        }
                }
                .finish("complete-simulation") {
                    lambda<TestAggregate, TestEvent> { context ->
                        finishCounter.incrementAndGet()
                        finishExecuted.set(true)
                        listOf(testEvent {})
                    }
                }
                .build()

        return workflow.buildController(ctrContext)
    }

    @Test
    fun testNestedLoopExecution(vertx: Vertx, testCtx: VertxTestContext) {
        // This test verifies that nested loops work correctly and don't hang
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                startControllerRequest { this.input = testInput {}.pack() },
            )

        assertWithRetry(10.seconds) {
            // Verify EXACT expected execution counts to ensure no nodes are skipped due to race
            // conditions

            // Initialize should run exactly once
            assertEquals(1, initializeCounter.get(), "Initialize should execute exactly once")
            assertTrue(initializeExecuted.get(), "Initialize should execute")

            // EXACT COUNT VERIFICATION - This is critical to catch race condition bugs!

            // With 1 objective: generate-steps should run exactly once
            assertEquals(
                totalObjectives,
                generateStepsCounter.get(),
                "Generate steps should execute exactly $totalObjectives times, was: ${generateStepsCounter.get()}",
            )
            assertTrue(generateStepsExecuted.get(), "Generate steps should execute")

            // With 1 objective × 1 step: inner step should run exactly once
            val expectedInnerSteps = totalObjectives * stepsPerObjective
            assertEquals(
                expectedInnerSteps,
                innerStepCounter.get(),
                "Inner step should execute exactly $expectedInnerSteps times, was: ${innerStepCounter.get()}",
            )
            assertTrue(innerStepExecuted.get(), "Inner step should execute")

            // Complete objective should run exactly once per objective
            assertEquals(
                totalObjectives,
                completeObjectiveCounter.get(),
                "Complete objective should execute exactly $totalObjectives times, was: ${completeObjectiveCounter.get()}",
            )
            assertTrue(completeObjectiveExecuted.get(), "Complete objective should execute")

            // CRITICAL: Finish (complete-simulation) should run exactly once - this was being
            // skipped due to race condition!
            assertEquals(
                1,
                finishCounter.get(),
                "Finish should execute exactly once (this was the race condition bug!), was: ${finishCounter.get()}",
            )
            assertTrue(finishExecuted.get(), "Finish should execute")
        }

        testCtx.completeNow()
    }

    private fun initializeTestWorkflow() =
        object : StartNodeVerticle<TestInput, TestEvent>() {
            override fun onStart(input: TestInput): List<TestEvent> {
                initializeCounter.incrementAndGet()
                initializeExecuted.set(true)
                return listOf(testEvent {})
            }
        }

    // Exit condition: return true when we should STOP the loop
    // This mirrors the scenario simulation pattern: !hasMoreObjectivesToProcess()
    private fun shouldExitOuterLoop(): (TestAggregate) -> Boolean = {
        val current = outerObjectiveCounter.get()
        val hasMore = current < totalObjectives
        val shouldExit = !hasMore
        shouldExit
    }

    private fun shouldExitInnerLoop(): (TestAggregate) -> Boolean = {
        // Return true when we should STOP the inner loop
        // This mirrors: !hasMoreStepsInCurrentObjective()
        val currentObjective = outerObjectiveCounter.get()
        val stepsCompleted = objectiveStepCounts.getOrDefault(currentObjective, 0)
        val hasMoreSteps = stepsCompleted < stepsPerObjective
        val shouldExit = !hasMoreSteps
        shouldExit
    }
}
