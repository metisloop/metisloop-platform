package metisloop.workflow.runtime

import metisloop.workflow.domain.lambda
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.graph.builder.FluentWorkflowBuilder
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.testEvent

class CompleteValidationTest {

    @Test
    fun `workflow without complete step should throw validation error`() {
        val exception =
            assertThrows<IllegalArgumentException> {
                FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                    .start("init") {
                        object : StartNodeVerticle<TestInput, TestEvent>() {
                            override fun onStart(input: TestInput): List<TestEvent> = emptyList()
                        }
                    }
                    .step("some-step") {
                        lambda<TestAggregate, TestEvent> { context -> listOf(testEvent {}) }
                    }
                    .build()
            }

        assertTrue(exception.message?.contains("finish") == true)
        assertTrue(exception.message?.contains("terminate execution") == true)
    }

    @Test
    fun `workflow with complete step should build successfully`() {
        // This should not throw
        val workflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("init") {
                    object : StartNodeVerticle<TestInput, TestEvent>() {
                        override fun onStart(input: TestInput): List<TestEvent> = emptyList()
                    }
                }
                .step("some-step") {
                    lambda<TestAggregate, TestEvent> { context -> listOf(testEvent {}) }
                }
                .finish("success-completion") {
                    lambda<TestAggregate, TestEvent> { context -> listOf(testEvent {}) }
                }
                .build()

        assertTrue(workflow.nodes.isNotEmpty())
    }

    @Test
    fun `workflow with multiple complete steps should build successfully`() {
        // This should not throw
        val workflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("init") {
                    object : StartNodeVerticle<TestInput, TestEvent>() {
                        override fun onStart(input: TestInput): List<TestEvent> = emptyList()
                    }
                }
                .route({ true }) { route ->
                    route.finish("success-completion") {
                        lambda<TestAggregate, TestEvent> { context -> listOf(testEvent {}) }
                    }
                }
                .build()

        assertTrue(workflow.nodes.isNotEmpty())
    }

    @Test
    fun `workflow with complete in loop should build successfully`() {
        // This should not throw
        val workflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("init") {
                    object : StartNodeVerticle<TestInput, TestEvent>() {
                        override fun onStart(input: TestInput): List<TestEvent> = emptyList()
                    }
                }
                .whileTrue({ true }) { loop ->
                    loop
                        .step("process-step") {
                            lambda<TestAggregate, TestEvent> { context -> listOf(testEvent {}) }
                        }
                        .route({ true }) { route ->
                            route.finish("early-exit") {
                                lambda<TestAggregate, TestEvent> { context -> listOf(testEvent {}) }
                            }
                        }
                }
                .build()

        assertTrue(workflow.nodes.isNotEmpty())
    }
}
