package metisloop.workflow.graph.builder

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.verticle.InputNodeVerticle
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.graph.Edge
import metisloop.workflow.graph.EdgeType
import metisloop.workflow.graph.Node

/**
 * Tracks all possible exit points from a loop construct. Separates loop-specific exit semantics
 * from general node convergence.
 */
internal data class LoopExitPoints<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    /** Nodes that are exits when the loop executes and completes normally */
    val normalExits: MutableList<Node<INPUT, AGGREGATE, EVENT>> = mutableListOf(),

    /** Nodes that serve as bypasses when the loop never executes (condition false from start) */
    val bypassExits: MutableList<Node<INPUT, AGGREGATE, EVENT>> = mutableListOf(),

    /** The exit condition for this loop (!continueCondition) */
    val exitCondition: (AGGREGATE) -> Boolean,
)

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

    internal var loopExitPoints: LoopExitPoints<INPUT, AGGREGATE, EVENT>? = null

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
            // Handle route convergence
            if (pendingRouteEndNodes.isNotEmpty()) {
                pendingRouteEndNodes.forEach { routeEndNode ->
                    routeEndNode.children += Edge(node, joinFromAny = true)
                }
                pendingRouteEndNodes.clear()
                routeSourceNode = null
            }
            // Handle nested loop exits
            else if (loopExitPoints != null) {
                val exitPoints = loopExitPoints!!

                // Connect all normal exits (loop completed)
                exitPoints.normalExits.forEach { exitNode ->
                    exitNode.children +=
                        Edge(node, condition = exitPoints.exitCondition, joinFromAny = true)
                }

                // Connect bypass exits (loop never executed)
                // Only if not already in normal exits (prevents duplicate edges)
                exitPoints.bypassExits.forEach { bypassNode ->
                    if (!exitPoints.normalExits.contains(bypassNode)) {
                        bypassNode.children +=
                            Edge(node, condition = exitPoints.exitCondition, joinFromAny = true)
                    }
                }

                loopExitPoints = null
            }
            // Normal sequential connection
            else {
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
    fun input(
        nodeId: String,
        action: () -> InputNodeVerticle<INPUT, AGGREGATE, EVENT>,
    ): FluentLoopBuilder<INPUT, AGGREGATE, EVENT> {
        val node = parentBuilder.nodeMap.getOrPut(nodeId) { Node(nodeId, action) }

        if (startNode == null) {
            startNode = node
        } else {
            if (pendingRouteEndNodes.isNotEmpty()) {
                pendingRouteEndNodes.forEach { routeEndNode ->
                    routeEndNode.children += Edge(node, joinFromAny = true)
                }
                pendingRouteEndNodes.clear()
                routeSourceNode = null
            } else if (loopExitPoints != null) {
                val exitPoints = loopExitPoints!!

                exitPoints.normalExits.forEach { exitNode ->
                    exitNode.children +=
                        Edge(node, condition = exitPoints.exitCondition, joinFromAny = true)
                }

                exitPoints.bypassExits.forEach { bypassNode ->
                    if (!exitPoints.normalExits.contains(bypassNode)) {
                        bypassNode.children +=
                            Edge(node, condition = exitPoints.exitCondition, joinFromAny = true)
                    }
                }

                loopExitPoints = null
            } else {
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
                // Use CONDITIONAL_ENTRY edge type to ensure route is evaluated before loop-back
                // This ensures routes inside loops fire on each iteration when condition is true
                last.children +=
                    Edge(startNode, condition = condition, edgeType = EdgeType.CONDITIONAL_ENTRY)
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
                            edgeType = EdgeType.LOOP_BACK,
                        )
                }
            }
        }

        // Connect the nested loop's start node to this loop
        if (nestedLoopBuilder.startNode != null) {
            if (startNode == null) {
                startNode = nestedLoopBuilder.startNode
            } else {
                if (pendingRouteEndNodes.isNotEmpty()) {
                    pendingRouteEndNodes.forEach { routeEndNode ->
                        routeEndNode.children +=
                            Edge(nestedLoopBuilder.startNode!!, joinFromAny = true)
                    }
                    pendingRouteEndNodes.clear()
                    routeSourceNode = null
                } else {
                    // Add condition check before entering nested loop
                    lastNode?.let { last ->
                        last.children +=
                            Edge(
                                nestedLoopBuilder.startNode!!,
                                condition = continueCondition,
                                edgeType = EdgeType.CONDITIONAL_ENTRY,
                            )

                        // Create exit points structure
                        val exitPoints =
                            LoopExitPoints<INPUT, AGGREGATE, EVENT>(exitCondition = exitCondition)

                        // Normal exits: from nested loop completion
                        nestedLoopBuilder.lastNode?.let { exitPoints.normalExits.add(it) }
                        exitPoints.normalExits.addAll(nestedLoopBuilder.pendingRouteEndNodes)

                        // Bypass exit: from pre-loop node when condition is false from start
                        exitPoints.bypassExits.add(last)

                        // Store for next step or parent loop-back to handle
                        this.loopExitPoints = exitPoints
                    }
                }
            }

            // Clear lastNode since we're using loopExitPoints
            lastNode = null
        }

        return this
    }
}
