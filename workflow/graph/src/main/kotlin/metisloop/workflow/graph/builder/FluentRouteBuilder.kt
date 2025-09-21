package metisloop.workflow.graph.builder

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.verticle.PromptNodeVerticle
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.graph.Edge
import metisloop.workflow.graph.Node

/**
 * Fluent builder for route constructs in workflows.
 *
 * Provides a fluent interface for defining conditional execution paths within workflows. Routes
 * allow for branching logic where different steps are executed based on aggregate state.
 */
class FluentRouteBuilder<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    private val routeId: String,
    private val parentBuilder: FluentWorkflowBuilder<INPUT, AGGREGATE, EVENT>,
) {
    internal var startNode: Node<INPUT, AGGREGATE, EVENT>? = null
    internal var lastNode: Node<INPUT, AGGREGATE, EVENT>? = null

    /**
     * Defines a processing step within the route.
     *
     * @param nodeId Unique identifier for this step node
     * @param action Factory function that creates the StepNodeVerticle to execute the step logic
     * @return This route builder for method chaining
     */
    fun step(
        nodeId: String,
        retries: Int = 0,
        action: () -> StepNodeVerticle<AGGREGATE, EVENT>,
    ): FluentRouteBuilder<INPUT, AGGREGATE, EVENT> {
        val node =
            parentBuilder.nodeMap.getOrPut(nodeId) {
                Node(nodeId = nodeId, verticle = action, retries = retries)
            }

        if (startNode == null) {
            startNode = node
        } else {
            // Normal connection from lastNode to this step
            lastNode?.let { last -> last.children += Edge(node) }
        }

        lastNode = node
        return this
    }

    /**
     * Defines a prompt step within the route that can request user input.
     *
     * @param nodeId Unique identifier for this prompt node
     * @param action Factory function that creates the PromptNodeVerticle to handle input requests
     * @return This route builder for method chaining
     */
    fun prompt(
        nodeId: String,
        action: () -> PromptNodeVerticle<INPUT, AGGREGATE, EVENT>,
    ): FluentRouteBuilder<INPUT, AGGREGATE, EVENT> {
        val node = parentBuilder.nodeMap.getOrPut(nodeId) { Node(nodeId, action) }

        if (startNode == null) {
            startNode = node
        } else {
            // Normal connection from lastNode to this step
            lastNode?.let { last -> last.children += Edge(node) }
        }

        lastNode = node
        return this
    }

    /**
     * Defines a finish step within the route that terminates this execution path.
     *
     * @param nodeId Unique identifier for the finish node
     * @param action Factory function that creates the StepNodeVerticle for finish logic
     * @return This route builder for method chaining
     */
    fun finish(
        nodeId: String,
        action: () -> StepNodeVerticle<AGGREGATE, EVENT>,
    ): FluentRouteBuilder<INPUT, AGGREGATE, EVENT> {
        val node = parentBuilder.nodeMap.getOrPut(nodeId) { Node(nodeId, action) }
        parentBuilder.finishNodes.add(nodeId)

        if (startNode == null) {
            startNode = node
        } else {
            // Normal connection from lastNode to this finish step
            lastNode?.let { last -> last.children += Edge(node) }
        }

        // Finish steps are terminal - they don't update lastNode for route convergence
        return this
    }
}
