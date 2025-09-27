package metisloop.workflow.graph.builder

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.verticle.PromptNodeVerticle
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.graph.Edge
import metisloop.workflow.graph.EdgeType
import metisloop.workflow.graph.Node

/**
 * Fluent builder for loop constructs in workflows.
 *
 * Provides a fluent interface for defining repeating workflow structures with conditional exit.
 * Loop bodies can contain steps, routing, and nested structures.
 */
class FluentLoopBuilder<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    private val parentBuilder: FluentWorkflowBuilder<INPUT, AGGREGATE, EVENT>,
    private val exitCondition: (AGGREGATE) -> Boolean,
) {
    internal var startNode: Node<INPUT, AGGREGATE, EVENT>? = null
    internal var lastNode: Node<INPUT, AGGREGATE, EVENT>? = null
    internal val pendingRouteEndNodes = mutableListOf<Node<INPUT, AGGREGATE, EVENT>>()
    private var routeSourceNode: Node<INPUT, AGGREGATE, EVENT>? = null

    internal var pendingNestedLoopBuilder: FluentLoopBuilder<INPUT, AGGREGATE, EVENT>? = null

    /**
     * Defines a processing step within the loop body.
     *
     * @param nodeId Unique identifier for this step node
     * @param action Factory function that creates the StepNodeVerticle to execute the step logic
     * @return This loop builder for method chaining
     */
    fun step(
        nodeId: String,
        retries: Int = 0,
        action: () -> StepNodeVerticle<AGGREGATE, EVENT>,
    ): FluentLoopBuilder<INPUT, AGGREGATE, EVENT> {
        val node =
            parentBuilder.nodeMap.getOrPut(nodeId) {
                Node(nodeId = nodeId, verticle = action, retries = retries)
            }

        if (startNode == null) {
            startNode = node
        } else {
            // Connect all pending route end nodes to this step (for route convergence)
            if (pendingRouteEndNodes.isNotEmpty()) {
                pendingRouteEndNodes.forEach { routeEndNode ->
                    routeEndNode.children += Edge(node, joinFromAny = true)
                }
                pendingRouteEndNodes.clear()
                routeSourceNode = null
            }
            if (pendingNestedLoopBuilder != null) {
                val nestedLoopBuilder = pendingNestedLoopBuilder!!
                nestedLoopBuilder.lastNode!!.children +=
                    Edge(node, condition = nestedLoopBuilder.exitCondition, joinFromAny = true)
                pendingNestedLoopBuilder = null
            } else {
                // Normal connection from lastNode to this step
                lastNode?.let { last -> last.children += Edge(node) }
            }
        }

        lastNode = node
        return this
    }

    /**
     * Defines a prompt step within the loop body that can request user input.
     *
     * @param nodeId Unique identifier for this prompt node
     * @param action Factory function that creates the PromptNodeVerticle to handle input requests
     * @return This loop builder for method chaining
     */
    fun prompt(
        nodeId: String,
        action: () -> PromptNodeVerticle<INPUT, AGGREGATE, EVENT>,
    ): FluentLoopBuilder<INPUT, AGGREGATE, EVENT> {
        val node = parentBuilder.nodeMap.getOrPut(nodeId) { Node(nodeId, action) }

        if (startNode == null) {
            startNode = node
        } else {
            // Connect all pending route end nodes to this step (for route convergence)
            if (pendingRouteEndNodes.isNotEmpty()) {
                pendingRouteEndNodes.forEach { routeEndNode ->
                    routeEndNode.children += Edge(node, joinFromAny = true)
                }
                pendingRouteEndNodes.clear()
                routeSourceNode = null
            } else {
                // Normal connection from lastNode to this step
                lastNode?.let { last -> last.children += Edge(node) }
            }
        }

        lastNode = node
        return this
    }

    /**
     * Defines a conditional route within the loop body.
     *
     * @param condition Function that evaluates the aggregate to determine if this route should
     *   execute
     * @param build Fluent builder function that defines the steps in this route
     * @return This loop builder for method chaining
     */
    fun route(
        condition: (AGGREGATE) -> Boolean = { true },
        build:
            (FluentRouteBuilder<INPUT, AGGREGATE, EVENT>) -> FluentRouteBuilder<
                    INPUT,
                    AGGREGATE,
                    EVENT,
                >,
    ): FluentLoopBuilder<INPUT, AGGREGATE, EVENT> {
        val routeBuilder =
            FluentRouteBuilder<INPUT, AGGREGATE, EVENT>(
                "loop-route-${parentBuilder.nodeMap.size}",
                parentBuilder,
            )
        build(routeBuilder)

        // Connect from current lastNode
        lastNode?.let { last ->
            routeBuilder.startNode?.let { startNode ->
                last.children += Edge(startNode, condition = condition)
            }
            if (routeSourceNode == null) routeSourceNode = last
        }

        // Add the route end node to pending route end nodes for convergence
        routeBuilder.lastNode?.let { pendingRouteEndNodes.add(it) }

        return this
    }

    /**
     * Defines a nested loop within this loop body that continues while a condition is true.
     *
     * @param continueCondition Function that evaluates the aggregate to determine if the nested
     *   loop should continue
     * @param build Fluent builder function that defines the nested loop body
     * @return This loop builder for method chaining
     */
    fun whileTrue(
        continueCondition: (AGGREGATE) -> Boolean,
        build:
            (FluentLoopBuilder<INPUT, AGGREGATE, EVENT>) -> FluentLoopBuilder<
                    INPUT,
                    AGGREGATE,
                    EVENT,
                >,
    ): FluentLoopBuilder<INPUT, AGGREGATE, EVENT> {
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
                            edgeType = EdgeType.LOOP_CONTROL,
                        )
                }
            }
        }

        // Connect the nested loop's start node to this loop
        if (nestedLoopBuilder.startNode != null) {
            if (startNode == null) {
                startNode = nestedLoopBuilder.startNode
            } else {
                // Connect all pending route end nodes to nested loop start
                if (pendingRouteEndNodes.isNotEmpty()) {
                    pendingRouteEndNodes.forEach { routeEndNode ->
                        routeEndNode.children +=
                            Edge(nestedLoopBuilder.startNode!!, joinFromAny = true)
                    }
                    pendingRouteEndNodes.clear()
                    routeSourceNode = null
                } else {
                    // Normal connection from lastNode to nested loop
                    lastNode?.let { last -> last.children += Edge(nestedLoopBuilder.startNode!!) }
                }
            }

            // Propagate nested exits to outer for proper loop-back coverage
            nestedLoopBuilder.pendingRouteEndNodes.forEach { pendingRouteEndNodes.add(it) }
            lastNode =
                if (nestedLoopBuilder.lastNode != null) {
                    // If no pending routes, treat nested last as outer last
                    nestedLoopBuilder.lastNode
                } else {
                    // If nested ends with unresolved routes, don't set lastNode (use pending for
                    // convergence)
                    null
                }
            this.pendingNestedLoopBuilder = nestedLoopBuilder
        }

        return this
    }
}
