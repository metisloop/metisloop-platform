package metisloop.workflow.graph.builder

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.verticle.PromptNodeVerticle
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.graph.WorkflowGraph

/**
 * Type-safe workflow builder interface that enforces starting with a `start()` call.
 *
 * This interface only exposes the `start()` method, ensuring that workflows must begin with a start
 * node before any other operations can be performed.
 *
 * @param INPUT The protobuf message type for workflow input
 * @param AGGREGATE The protobuf message type for workflow aggregate state
 * @param EVENT The protobuf message type for domain events
 */
sealed interface WorkflowBuilderStart<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
> {
    /**
     * Defines the start step that receives the initial workflow input. Every workflow must have
     * exactly one start step that processes the initial INPUT message. This step is automatically
     * executed first when the workflow starts.
     *
     * @param nodeId Unique identifier for this start node
     * @param action Factory function that creates the StartNodeVerticle to handle the input
     * @return WorkflowBuilderActive for continued method chaining with all workflow operations
     */
    fun start(
        nodeId: String,
        action: () -> StartNodeVerticle<INPUT, EVENT>,
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT>
}

/**
 * Active workflow builder interface that exposes all workflow building operations.
 *
 * This interface is returned after calling `start()` and provides access to all workflow
 * construction methods including steps, loops, routing, parallel execution, and termination
 * operations.
 *
 * @param INPUT The protobuf message type for workflow input
 * @param AGGREGATE The protobuf message type for workflow aggregate state
 * @param EVENT The protobuf message type for domain events
 */
sealed interface WorkflowBuilderActive<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
> {
    /** Defines a processing step that operates on the workflow aggregate state. */
    fun step(
        nodeId: String,
        retries: Int = 0,
        action: () -> StepNodeVerticle<AGGREGATE, EVENT>,
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT>

    /** Defines a prompt step that can request user input during workflow execution. */
    fun prompt(
        nodeId: String,
        action: () -> PromptNodeVerticle<INPUT, AGGREGATE, EVENT>,
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT>

    /** Creates a loop that repeats a sequence of steps while a specified condition is true. */
    fun whileTrue(
        continueCondition: (AGGREGATE) -> Boolean,
        build:
            (FluentLoopBuilder<INPUT, AGGREGATE, EVENT>) -> FluentLoopBuilder<
                    INPUT,
                    AGGREGATE,
                    EVENT,
                >,
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT>

    /** Creates a parallel execution block where all steps within the block execute concurrently. */
    fun parallel(
        build:
            (FluentParallelBuilder<INPUT, AGGREGATE, EVENT>) -> FluentParallelBuilder<
                    INPUT,
                    AGGREGATE,
                    EVENT,
                >
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT>

    /** Defines a conditional route that executes when the specified condition is true. */
    fun route(
        condition: (AGGREGATE) -> Boolean = { true },
        build:
            (FluentRouteBuilder<INPUT, AGGREGATE, EVENT>) -> FluentRouteBuilder<
                    INPUT,
                    AGGREGATE,
                    EVENT,
                >,
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT>

    /** Defines a terminal finish step that signals the end of a workflow execution path. */
    fun finish(
        nodeId: String,
        action: () -> StepNodeVerticle<AGGREGATE, EVENT>,
    ): WorkflowBuilderFinish<INPUT, AGGREGATE, EVENT>

    /** Defines an error handling step that is executed when any step in the workflow fails. */
    fun onError(
        nodeId: String,
        verticle: () -> StepNodeVerticle<AGGREGATE, EVENT>,
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT>

    /** Builds the final workflow graph from the defined steps and connections. */
    fun build(): WorkflowGraph<INPUT, AGGREGATE, EVENT>
}

/**
 * Finish workflow builder interface that only allows building after finish operations.
 *
 * This interface is returned after calling finish operations like `finish()` to ensure that no
 * additional workflow operations can be performed. Only `build()` is available to finalize the
 * workflow graph.
 *
 * @param INPUT The protobuf message type for workflow input
 * @param AGGREGATE The protobuf message type for workflow aggregate state
 * @param EVENT The protobuf message type for domain events
 */
sealed interface WorkflowBuilderFinish<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
> {
    /** Builds the final workflow graph from the defined steps and connections. */
    fun build(): WorkflowGraph<INPUT, AGGREGATE, EVENT>
}
