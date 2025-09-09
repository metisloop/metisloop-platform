package metisloop.workflow.runtime

import metisloop.workflow.domain.lambda
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.graph.builder.FluentWorkflowBuilder
import org.junit.jupiter.api.Test
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.testEvent

/**
 * This test demonstrates the compile-time safety of the workflow builder. It shows that workflows
 * must start with `.start()` and provides examples of both valid and invalid (commented out) usage
 * patterns.
 */
class WorkflowBuilderCompileTimeSafetyTest {

    @Test
    fun `workflow builder enforces start-first pattern at compile time`() {
        // Valid: Must start with .start()
        val validWorkflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("init") {
                    object : StartNodeVerticle<TestInput, TestEvent>() {
                        override fun onStart(input: TestInput): List<TestEvent> = emptyList()
                    }
                }
                .step("process") { lambda<TestAggregate, TestEvent> { listOf(testEvent {}) } }
                .finish("complete") { lambda<TestAggregate, TestEvent> { listOf(testEvent {}) } }
                .build()

        // The following patterns should cause COMPILE-TIME ERRORS if uncommented:

        /*
        // ❌ This should NOT compile - step() cannot be called directly after buildWorkflow()
        val invalidWorkflow1 = buildWorkflow<TestInput, TestAggregate, TestEvent>()
            .step("process") { lambda<TestAggregate, TestEvent> { listOf(testEvent {}) } }
            .build()
        */

        /*
        // ❌ This should NOT compile - whileTrue() cannot be called directly after buildWorkflow()
        val invalidWorkflow2 = buildWorkflow<TestInput, TestAggregate, TestEvent>()
            .whileTrue({ true }) { loop ->
                loop.step("process") { lambda<TestAggregate, TestEvent> { listOf(testEvent {}) } }
            }
            .build()
        */

        /*
        // ❌ This should NOT compile - parallel() cannot be called directly after buildWorkflow()
        val invalidWorkflow3 = buildWorkflow<TestInput, TestAggregate, TestEvent>()
            .parallel { parallel ->
                parallel.step("process") { lambda<TestAggregate, TestEvent> { listOf(testEvent {}) } }
            }
            .build()
        */

        /*
        // ❌ This should NOT compile - route() cannot be called directly after buildWorkflow()
        val invalidWorkflow4 = buildWorkflow<TestInput, TestAggregate, TestEvent>()
            .route { route ->
                route.step("process") { lambda<TestAggregate, TestEvent> { listOf(testEvent {}) } }
            }
            .build()
        */

        /*
        // ❌ This should NOT compile - finish() cannot be called directly after buildWorkflow()
        val invalidWorkflow5 = buildWorkflow<TestInput, TestAggregate, TestEvent>()
            .finish("complete") { lambda<TestAggregate, TestEvent> { listOf(testEvent {}) } }
            .build()
        */

        /*
        // ❌ This should NOT compile - prompt() cannot be called directly after buildWorkflow()
        val invalidWorkflow6 = buildWorkflow<TestInput, TestAggregate, TestEvent>()
            .prompt("ask") { /* ... */ }
            .build()
        */

        // Valid workflow with multiple steps after start()
        val complexValidWorkflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("init") {
                    object : StartNodeVerticle<TestInput, TestEvent>() {
                        override fun onStart(input: TestInput): List<TestEvent> = emptyList()
                    }
                }
                .step("step1") { lambda<TestAggregate, TestEvent> { listOf(testEvent {}) } }
                .step("step2") { lambda<TestAggregate, TestEvent> { listOf(testEvent {}) } }
                .whileTrue({ false }) { loop ->
                    loop.step("loop-step") {
                        lambda<TestAggregate, TestEvent> { listOf(testEvent {}) }
                    }
                }
                .parallel { parallel ->
                    parallel.step("parallel-step") {
                        lambda<TestAggregate, TestEvent> { listOf(testEvent {}) }
                    }
                }
                .route({ true }) { route ->
                    route.step("route-step") {
                        lambda<TestAggregate, TestEvent> { listOf(testEvent {}) }
                    }
                }
                .finish("complete") { lambda<TestAggregate, TestEvent> { listOf(testEvent {}) } }
                .build()

        // Test passes if compilation succeeds (which it should with the valid workflows only)
        assert(validWorkflow.nodes.isNotEmpty())
        assert(complexValidWorkflow.nodes.isNotEmpty())
    }
}
