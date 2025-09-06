package metisloop.workflow.graph

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.graph.builder.FluentWorkflowBuilder
import metisloop.workflow.graph.builder.WorkflowBuilderStart

/**
 * Top-level function to create a workflow using the Fluent API builder pattern.
 *
 * This function provides a clean entry point for defining workflows with fluent method chaining.
 * The returned builder enforces that workflows must start with a `.start()` call before any other
 * operations can be performed, providing compile-time safety.
 *
 * Example usage:
 * ```kotlin
 * val workflow = buildWorkflow<MyInput, MyAggregate, MyEvent>()
 *   .start("init") { steps.initializeWorkflow }  // Required first step
 *   .step("process") { steps.processData }       // Now available
 *   .finish("complete") { steps.completeWorkflow }
 *   .build()
 * ```
 *
 * @param INPUT The protobuf message type for workflow input
 * @param AGGREGATE The protobuf message type for workflow aggregate state
 * @param EVENT The protobuf message type for domain events
 * @return WorkflowBuilderStart that only exposes the start() method initially
 */
fun <
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
> buildWorkflow(): WorkflowBuilderStart<INPUT, AGGREGATE, EVENT> {
    return FluentWorkflowBuilder<INPUT, AGGREGATE, EVENT>()
}

inline fun <reified AGGREGATE : GeneratedMessage, reified EVENT : GeneratedMessage> lambda(
    noinline block: (AGGREGATE) -> List<EVENT>
): StepNodeVerticle<AGGREGATE, EVENT> =
    object : StepNodeVerticle<AGGREGATE, EVENT>() {
        override fun onStep(aggregate: AGGREGATE): List<EVENT> {
            return block(aggregate)
        }
    }
