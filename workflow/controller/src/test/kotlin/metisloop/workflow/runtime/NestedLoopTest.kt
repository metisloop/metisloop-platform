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
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.graph.buildWorkflow
import metisloop.workflow.graph.lambda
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
 * This test demonstrates a bug in the nested loop implementation where the continuation
 * condition is incorrectly treated as an exit condition.
 * 
 * EXPECTED BEHAVIOR:
 * - hasMoreStepsInCurrentObjective() returns true → inner loop should CONTINUE
 * - hasMoreStepsInCurrentObjective() returns false → inner loop should EXIT
 * 
 * ACTUAL BUGGY BEHAVIOR: 
 * - hasMoreStepsInCurrentObjective() returns true → inner loop EXITS immediately
 * - This causes the inner loop to never execute, making nested loops unusable
 * 
 * The bug is in FluentLoopBuilder.kt line 178:
 *   Edge(nestedLoopBuilder.startNode!!, stopLoopIf = exitCondition)
 * Should be:
 *   Edge(nestedLoopBuilder.startNode!!, stopLoopIf = { !exitCondition(it) })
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

    // Test configuration - simulate processing 2 objectives, each with 2 steps
    private val totalObjectives = 2
    private val stepsPerObjective = 2
    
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
            buildWorkflow<TestInput, TestAggregate, TestEvent>()
                .start("initialize") { initializeTestWorkflow() }
                .loop(hasMoreObjectivesToProcess()) { objLoop ->
                    objLoop
                        .step("generate-steps-for-objective") {
                            lambda<TestAggregate, TestEvent> { context ->
                                generateStepsCounter.incrementAndGet()
                                generateStepsExecuted.set(true)
                                listOf(testEvent {})
                            }
                        }
                        .loop(hasMoreStepsInCurrentObjective()) { stepLoop ->
                            stepLoop.step("execute-step") {
                                lambda<TestAggregate, TestEvent> { context ->
                                    val currentObj = outerObjectiveCounter.get()
                                    val currentStepInObj = objectiveStepCounts.getOrPut(currentObj) { 0 }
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
            // The key test: verify that inner loop steps executed multiple times
            // This proves the nested loop bug is fixed
            assertTrue(
                innerStepCounter.get() >= 2,
                "Inner loop should execute at least 2 times (was: ${innerStepCounter.get()})"
            )

            // Verify all expected steps executed
            assertTrue(initializeExecuted.get(), "Initialize should execute")
            assertTrue(generateStepsExecuted.get(), "Generate steps should execute") 
            assertTrue(innerStepExecuted.get(), "Inner step should execute")
            assertTrue(completeObjectiveExecuted.get(), "Complete objective should execute")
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

    // Simplified conditions to avoid race conditions in test
    private fun hasMoreObjectivesToProcess(): (TestAggregate) -> Boolean = {
        val current = outerObjectiveCounter.get()
        current < totalObjectives
    }

    private fun hasMoreStepsInCurrentObjective(): (TestAggregate) -> Boolean = {
        // Return true to CONTINUE the inner loop, false to EXIT
        val currentObjective = outerObjectiveCounter.get()
        val stepsCompleted = objectiveStepCounts.getOrDefault(currentObjective, 0)
        val shouldContinue = stepsCompleted < stepsPerObjective
        println("Inner loop condition check: obj=$currentObjective, steps=$stepsCompleted/$stepsPerObjective, continue=$shouldContinue")
        shouldContinue
    }
}