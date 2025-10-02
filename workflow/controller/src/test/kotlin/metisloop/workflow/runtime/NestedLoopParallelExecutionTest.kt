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
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.testEvent
import test.metisloop.workflow.flows.testInput

/**
 * Test to reproduce the parallel execution issue in nested loops where a single node sends to
 * multiple destinations simultaneously.
 */
class NestedLoopParallelExecutionTest : VerticleTestCase() {

    private val workflowId = "parallel-execution-test"
    private val runId = "parallel-run-test"
    private val executionId = "parallel-123"
    private val eventAddress = "parallel.event.address"

    // Counters to track execution
    private val outerCounter = AtomicInteger(0)
    private val innerCounter = AtomicInteger(0)
    private val finishCounter = AtomicInteger(0)

    // Flags to detect parallel execution
    private val innerStepExecutions = AtomicInteger(0)
    private val outerStepExecutions = AtomicInteger(0)
    private val parallelExecutionDetected = AtomicBoolean(false)

    // Test configuration - designed to test proper sequential execution
    private val totalItems = 2
    private val stepsPerItem = 1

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
                .start("initialize") { initializeTestWorkflow() }
                .whileTrue(hasMoreItems()) { outerLoop ->
                    outerLoop.step("start-item") {
                        lambda<TestAggregate, TestEvent> { _ ->
                            val executions = outerStepExecutions.incrementAndGet()
                            println("DEBUG: start-item executed $executions times")
                            listOf(testEvent {})
                        }
                    }
                    outerLoop.whileTrue(hasMoreStepsInCurrentItem()) { innerLoop ->
                        innerLoop.step("process-step") {
                            lambda<TestAggregate, TestEvent> { _ ->
                                val executions = innerStepExecutions.incrementAndGet()
                                println("DEBUG: process-step executed $executions times")

                                val current = innerCounter.incrementAndGet()
                                println(
                                    "DEBUG: Processing step $current for item ${outerCounter.get()}"
                                )

                                // Check for parallel execution - if this step runs while outer step
                                // is also running
                                if (outerStepExecutions.get() > innerStepExecutions.get()) {
                                    parallelExecutionDetected.set(true)
                                    println(
                                        "ERROR: Parallel execution detected! Inner: ${innerStepExecutions.get()}, Outer: ${outerStepExecutions.get()}"
                                    )
                                }

                                listOf(testEvent {})
                            }
                        }
                    }
                    outerLoop.step("complete-item") {
                        lambda<TestAggregate, TestEvent> { _ ->
                            val completed = outerCounter.incrementAndGet()
                            println("DEBUG: Completed item ${completed - 1}")
                            listOf(testEvent {})
                        }
                    }
                }
                .finish("complete") {
                    lambda<TestAggregate, TestEvent> { _ ->
                        val count = finishCounter.incrementAndGet()
                        println("DEBUG: Finish called $count times")
                        listOf(testEvent {})
                    }
                }
                .build()

        return workflow.buildController(ctrContext)
    }

    @Test
    fun testNestedLoopParallelExecution(vertx: Vertx, testCtx: VertxTestContext) {
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                startControllerRequest { this.input = testInput {}.pack() },
            )

        assertWithRetry(15.seconds) {
            println(
                "DEBUG: Final state - outerCounter=${outerCounter.get()}, innerCounter=${innerCounter.get()}, finishCounter=${finishCounter.get()}"
            )
            println(
                "DEBUG: Step executions - inner=${innerStepExecutions.get()}, outer=${outerStepExecutions.get()}"
            )
            println("DEBUG: Parallel execution detected: ${parallelExecutionDetected.get()}")

            // The test should complete successfully without parallel execution
            assertEquals(totalItems, outerCounter.get(), "Outer counter should reach $totalItems")
            assertEquals(
                totalItems * stepsPerItem,
                innerCounter.get(),
                "Inner counter should be ${totalItems * stepsPerItem}",
            )
            assertEquals(1, finishCounter.get(), "Finish should be called exactly once")

            // Most importantly - detect if parallel execution occurred
            assertFalse(
                parallelExecutionDetected.get(),
                "Parallel execution should not occur in nested loops",
            )
        }

        testCtx.completeNow()
    }

    private fun initializeTestWorkflow() =
        object : StartNodeVerticle<TestInput, TestEvent>() {
            override fun onStart(input: TestInput): List<TestEvent> {
                println("DEBUG: Initializing parallel execution test")
                return listOf(testEvent {})
            }
        }

    private fun hasMoreItems(): (TestAggregate) -> Boolean = {
        val current = outerCounter.get()
        val hasMore = current < totalItems
        println("DEBUG: hasMoreItems - current=$current, total=$totalItems, hasMore=$hasMore")
        hasMore
    }

    private fun hasMoreStepsInCurrentItem(): (TestAggregate) -> Boolean = {
        val currentItem = outerCounter.get()
        val totalStepsProcessed = innerCounter.get()
        val stepsExpectedSoFar = currentItem * stepsPerItem
        val stepsForCurrentItem = totalStepsProcessed - stepsExpectedSoFar
        val hasMoreSteps = stepsForCurrentItem < stepsPerItem
        println(
            "DEBUG: hasMoreStepsInCurrentItem - currentItem=$currentItem, totalStepsProcessed=$totalStepsProcessed, stepsExpectedSoFar=$stepsExpectedSoFar, stepsForCurrentItem=$stepsForCurrentItem, hasMoreSteps=$hasMoreSteps"
        )
        hasMoreSteps
    }
}
