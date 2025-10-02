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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.testEvent
import test.metisloop.workflow.flows.testInput

/**
 * Test case that demonstrates the whileTrue execution order bug.
 *
 * BUG: Currently, the first step in a whileTrue loop executes BEFORE the condition is checked. This
 * test should FAIL initially, proving the bug exists.
 *
 * EXPECTED BEHAVIOR:
 * 1. SetConditionFalse step sets shouldContinue = false
 * 2. whileTrue condition { shouldContinue } evaluates to false
 * 3. Loop body step should NOT execute (counter should remain 0)
 *
 * ACTUAL BUGGY BEHAVIOR:
 * 1. SetConditionFalse step sets shouldContinue = false
 * 2. Loop body step executes immediately (counter becomes 1)
 * 3. THEN condition is checked and loop exits
 *
 * This test will initially FAIL (counter = 1 instead of 0), proving the race condition bug.
 */
class WhileTrueExecutionOrderTest : VerticleTestCase() {

    private val workflowId = "execution-order-test"
    private val runId = "execution-order-run"
    private val executionId = "execution-order-123"
    private val eventAddress = "execution.order.event.address"

    // Track whether the condition should allow loop execution
    private val shouldContinue = AtomicBoolean(true) // Start with true, will be set to false

    // Counter to track if loop body step executes (should remain 0 if bug is fixed)
    private val loopBodyExecutionCounter = AtomicInteger(0)

    // Flags to track execution flow
    private val conditionSetterExecuted = AtomicBoolean(false)
    private val loopBodyExecuted = AtomicBoolean(false)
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
                .start("initialize") { initializeTestWorkflow() }
                // Step that sets the condition to false BEFORE the loop
                .step("set-condition-false") {
                    lambda<TestAggregate, TestEvent> { _ ->
                        conditionSetterExecuted.set(true)
                        shouldContinue.set(false) // This should prevent loop from executing
                        listOf(testEvent {})
                    }
                }
                // This whileTrue should NOT execute its body because shouldContinue is false
                .whileTrue({ shouldContinue.get() }) { loop ->
                    loop.step("loop-body-step") {
                        lambda<TestAggregate, TestEvent> { _ ->
                            loopBodyExecutionCounter.incrementAndGet()
                            loopBodyExecuted.set(true)
                            // This step should NEVER execute if the bug is fixed!
                            listOf(testEvent {})
                        }
                    }
                }
                .finish("complete-workflow") {
                    lambda<TestAggregate, TestEvent> { _ ->
                        finishExecuted.set(true)
                        listOf(testEvent {})
                    }
                }
                .build()

        return workflow.buildController(ctrContext)
    }

    @Test
    fun testWhileTrueExecutionOrder(vertx: Vertx, testCtx: VertxTestContext) {
        // Start the workflow
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                startControllerRequest { this.input = testInput {}.pack() },
            )

        assertWithRetry(10.seconds) {
            // Verify the condition setter executed
            assertTrue(conditionSetterExecuted.get(), "Condition setter step should execute")

            // Verify condition is false
            assertFalse(shouldContinue.get(), "Condition should be false after setter step")

            // CRITICAL TEST: Loop body should NOT execute when condition is false
            // This assertion will FAIL initially, proving the bug exists
            assertEquals(
                0,
                loopBodyExecutionCounter.get(),
                "Loop body should NOT execute when condition is false (BUG: executes before condition check)",
            )
            assertFalse(loopBodyExecuted.get(), "Loop body step should not execute")

            // Verify workflow completes properly
            assertTrue(finishExecuted.get(), "Workflow should complete after skipping loop")
        }

        testCtx.completeNow()
    }

    private fun initializeTestWorkflow() =
        object : StartNodeVerticle<TestInput, TestEvent>() {
            override fun onStart(input: TestInput): List<TestEvent> {
                return listOf(testEvent {})
            }
        }
}
