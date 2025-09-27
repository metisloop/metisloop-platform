package metisloop.workflow.graph.builder

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.verticle.PromptNodeVerticle
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.graph.Edge
import metisloop.workflow.graph.EdgeType
import metisloop.workflow.graph.Node

/**
 * Fluent builder for parallel execution constructs in workflows.
 *
 * Provides a fluent interface for defining concurrent execution blocks where all steps within the
 * block execute simultaneously. A join node is automatically created to wait for all parallel steps
 * to complete before continuing.
 */
class FluentParallelBuilder<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(private val parentBuilder: FluentWorkflowBuilder<INPUT, AGGREGATE, EVENT>) {
    internal val parallelSteps = mutableListOf<Node<INPUT, AGGREGATE, EVENT>>()

    /**
     * Defines a processing step within the parallel block.
     *
     * @param nodeId Unique identifier for this step node
     * @param action Factory function that creates the StepNodeVerticle to execute the step logic
     * @return This parallel builder for method chaining
     */
    fun step(
        nodeId: String,
        action: () -> StepNodeVerticle<AGGREGATE, EVENT>,
    ): FluentParallelBuilder<INPUT, AGGREGATE, EVENT> {
        val node = parentBuilder.nodeMap.getOrPut(nodeId) { Node(nodeId, action) }
        parallelSteps.add(node)
        return this
    }

    /**
     * Defines a prompt step within the parallel block that can request user input.
     *
     * @param nodeId Unique identifier for this prompt node
     * @param action Factory function that creates the PromptNodeVerticle to handle input requests
     * @return This parallel builder for method chaining
     */
    fun prompt(
        nodeId: String,
        action: () -> PromptNodeVerticle<INPUT, AGGREGATE, EVENT>,
    ): FluentParallelBuilder<INPUT, AGGREGATE, EVENT> {
        val node = parentBuilder.nodeMap.getOrPut(nodeId) { Node(nodeId, action) }
        parallelSteps.add(node)
        return this
    }

    /**
     * Internal method to build the parallel structure and connect it to the workflow graph. This
     * method is called automatically by the parent workflow builder.
     */
    internal fun build() {
        if (parallelSteps.isEmpty()) return

        // Connect the parent's lastNode to all parallel nodes
        parentBuilder.lastNode?.let { last ->
            parallelSteps.forEach { parallelStep ->
                last.children +=
                    Edge(parallelStep, joinFromAny = false, edgeType = EdgeType.PARALLEL)
            }
        }

        // Add all parallel nodes to the pending exit nodes list so the next step
        // in the parent workflow will connect to ALL of them with joinFromAny = false
        // This means the next step will wait for ALL parallel nodes to complete
        parentBuilder.pendingLoopExitNodes.addAll(parallelSteps)

        // Clear the parent's lastNode since we're using pendingLoopExitNodes
        parentBuilder.lastNode = null
    }
}
