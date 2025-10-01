package metisloop.workflow.graph.builder

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.verticle.PromptNodeVerticle
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.graph.Edge
import metisloop.workflow.graph.EdgeType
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

    /**
     * Defines a nested loop within this route that continues while a condition is true.
     *
     * @param continueCondition Function that evaluates the aggregate to determine if the nested
     *   loop should continue
     * @param build Fluent builder function that defines the nested loop body
     * @return This route builder for method chaining
     */
    fun whileTrue(
        continueCondition: (AGGREGATE) -> Boolean,
        build:
            (FluentLoopBuilder<INPUT, AGGREGATE, EVENT>) -> FluentLoopBuilder<
                    INPUT,
                    AGGREGATE,
                    EVENT,
                >,
    ): FluentRouteBuilder<INPUT, AGGREGATE, EVENT> {
        // Convert continueCondition to exitCondition for internal use
        val exitCondition: (AGGREGATE) -> Boolean = { !continueCondition(it) }

        val nestedLoopBuilder = FluentLoopBuilder(parentBuilder, exitCondition)
        build(nestedLoopBuilder)

        // First, create the internal loop-back edges for the nested loop
        if (nestedLoopBuilder.startNode != null) {
            val allEndNodes =
                listOfNotNull(nestedLoopBuilder.lastNode) + nestedLoopBuilder.pendingRouteEndNodes
            allEndNodes.forEach { endNode ->
                // Create the loop back edge (stop when exit condition is true, i.e., when continue
                // condition is false)
                nestedLoopBuilder.startNode?.let { start ->
                    endNode.children +=
                        Edge(
                            start,
                            stopLoopIf = exitCondition,
                            joinFromAny = true,
                            edgeType = EdgeType.LOOP_BACK,
                        )
                }
            }
        }

        // Connect the nested loop's start node to this route
        if (nestedLoopBuilder.startNode != null) {
            if (startNode == null) {
                startNode = nestedLoopBuilder.startNode
            } else {
                // Conditional connection from lastNode to nested loop
                lastNode?.let { last ->
                    last.children +=
                        Edge(
                            nestedLoopBuilder.startNode!!,
                            condition = continueCondition,
                            edgeType = EdgeType.CONDITIONAL_ENTRY,
                        )
                }
            }

            // Update lastNode to the nested loop's last node for continued chaining
            lastNode = nestedLoopBuilder.lastNode
        }

        return this
    }
}
