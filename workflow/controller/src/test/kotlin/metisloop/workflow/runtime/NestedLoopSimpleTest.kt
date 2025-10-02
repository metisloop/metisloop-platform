package metisloop.workflow.runtime

import io.vertx.core.Vertx
import io.vertx.junit5.VertxTestContext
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
import org.junit.jupiter.api.Test
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.testEvent
import test.metisloop.workflow.flows.testInput

/** Simple test to reproduce the scenario runner nested loop issue */
class NestedLoopSimpleTest : VerticleTestCase() {

    private val workflowId = "simple-nested-test"
    private val runId = "simple-run-test"
    private val executionId = "simple-123"
    private val eventAddress = "simple.event.address"

    // Counters similar to scenario runner
    private val outerCounter = AtomicInteger(0)
    private val innerCounter = AtomicInteger(0)
    private val finishCounter = AtomicInteger(0)

    // Test configuration - similar to scenario runner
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
                            println("DEBUG: Starting item ${outerCounter.get()}")
                            listOf(testEvent {})
                        }
                    }
                    outerLoop.whileTrue(hasMoreStepsInCurrentItem()) { innerLoop ->
                        innerLoop.step("process-step") {
                            lambda<TestAggregate, TestEvent> { _ ->
                                val current = innerCounter.incrementAndGet()
                                println(
                                    "DEBUG: Processing step $current for item ${outerCounter.get()}"
                                )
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
    fun testSimpleNestedLoopExecution(vertx: Vertx, testCtx: VertxTestContext) {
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

            // Should process exactly 2 items with 1 step each = 2 inner steps
            assertEquals(2, innerCounter.get(), "Inner steps should be exactly 2")

            // Outer counter should reach totalItems (2)
            assertEquals(totalItems, outerCounter.get(), "Outer counter should reach $totalItems")

            // Finish should be called exactly once
            assertEquals(1, finishCounter.get(), "Finish should be called exactly once")
        }

        testCtx.completeNow()
    }

    private fun initializeTestWorkflow() =
        object : StartNodeVerticle<TestInput, TestEvent>() {
            override fun onStart(input: TestInput): List<TestEvent> {
                println("DEBUG: Initializing simple test")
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
