package metisloop.workflow.controller

import com.google.protobuf.GeneratedMessage
import io.vertx.core.eventbus.Message
import metisloop.shared.lib.ext.pack
import metisloop.workflow.controller.publisher.ControllerPublisher
import metisloop.workflow.graph.Edge
import metisloop.workflow.graph.EdgeType
import metisloop.workflow.graph.Node
import metisloop.workflow.graph.WorkflowGraph
import org.slf4j.LoggerFactory

class ControllerRouter<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    private val workflowGraph: WorkflowGraph<INPUT, AGGREGATE, EVENT>,
    private val context: ControllerContext<INPUT, AGGREGATE, EVENT>,
    private val state: ControllerState<AGGREGATE>,
    private val controllerPublisher: ControllerPublisher,
    private val send: (String, GeneratedMessage) -> Unit,
) {

    private val logger = LoggerFactory.getLogger(this::class.java)

    private val nodes = workflowGraph.nodes

    private val parentCountMap: Map<String, Int> = buildParentCountMap(nodes)
    private val terminalNodeIds: Set<String> = findTerminalNodes(nodes)

    private fun buildParentCountMap(nodes: List<Node<INPUT, AGGREGATE, EVENT>>): Map<String, Int> =
        nodes
            .flatMap { parent ->
                parent.children.filter { !it.joinFromAny }.map { it.target.nodeId }
            }
            .groupingBy { it }
            .eachCount()

    private fun findTerminalNodes(nodes: List<Node<INPUT, AGGREGATE, EVENT>>): Set<String> =
        nodes.filter { it.children.isEmpty() }.mapTo(hashSetOf()) { it.nodeId }

    fun setupRouting(subscribeVerticleAddress: (String) -> Unit) {
        (nodes + listOfNotNull(workflowGraph.errorNode)).forEach { node ->
            subscribeVerticleAddress(context.resultNodeAddress(node.nodeId))
        }
    }

    fun handleStartRequest(msg: Message<StartControllerRequest>) {
        if (state.cancelled) {
            logger.info("🛑 Workflow start rejected - already cancelled")
            msg.reply(
                startControllerResponse {
                    this.success = false
                    this.errorMessage = "Workflow is cancelled"
                }
            )
            return
        }

        val request = msg.body()
        val startNode = nodes.firstOrNull() ?: error("Workflow has no start node")
        val inputAddress = context.inputNodeAddress(startNode.nodeId)

        logger.info("⚡️ Start message → $inputAddress")

        val domain = context.domain
        val emptyAggregate = domain.createEmptyAggregate()
        state.latestAggregate = emptyAggregate

        controllerPublisher.publishWorkflowStartedEvent()
        controllerPublisher.publishNodeStartedEvent(startNode.nodeId)
        state.currentRunningNodes.add(startNode.nodeId)

        val input = domain.unpackInput(request.input)
        send(inputAddress, input)

        msg.reply(StartControllerResponse.newBuilder().setSuccess(true).build())
    }

    fun handleCancelRequest(msg: Message<CancelControllerRequest>, tidyUp: () -> Unit) {
        val request = msg.body()
        val reason = request.reason.takeIf { it.isNotBlank() } ?: "user_requested"

        logger.info(
            "🛑 Cancellation requested for workflow ${context.flowId} (force=${request.force}, reason=$reason)"
        )

        if (state.cancelled) {
            logger.info("⚠️ Workflow already cancelled")
            msg.reply(CancelControllerResponse.newBuilder().setSuccess(false).build())
            return
        }

        state.cancelled = true
        state.cancellationReason = reason

        if (request.force) {
            logger.info("⚡ Force cancellation - immediate termination")
            handleForceCancellation(reason, state, tidyUp)
        } else {
            logger.info("🤝 Graceful cancellation - waiting for current nodes to complete")
            handleGracefulCancellation(reason, state)
        }

        msg.reply(CancelControllerResponse.newBuilder().setSuccess(true).build())
    }

    fun handleInputSubmission(msg: Message<SubmitInputControllerRequest>) {
        logger.info("Handling SubmitInputControllerRequest message")
        val request = msg.body()
        val inputAddress =
            state.pendingInputEvents.remove(request.inputId)
                ?: return msg.reply(
                    submitInputControllerResponse {
                        this.success = false
                        this.errorMessage = "Input id not found or already processed"
                    }
                )
        val input = context.domain.unpackInput(request.input)
        logger.info("Submitting input to address: $inputAddress")

        val payload =
            metisloop.workflow.domain.inputNodePayload {
                this.aggregate = state.latestAggregate!!.pack()
                this.input = input.pack()
            }
        send(inputAddress, payload)

        controllerPublisher.publishNodeInputReceived("blag", request.inputId, request.input)

        return msg.reply(submitInputControllerResponse { this.success = true })
    }

    fun routeChildren(
        node: Node<INPUT, AGGREGATE, EVENT>,
        aggregate: AGGREGATE,
        state: ControllerState<AGGREGATE>,
    ) {
        logger.info(
            "Evaluating edges for [${node.nodeId}] with ${node.children.size} children : ${node.children.map { it.target.nodeId }}"
        )

        // Detect edge types to determine routing strategy
        val hasLoopBackEdges = node.children.any { it.edgeType == EdgeType.LOOP_BACK }
        val hasParallelEdges = node.children.any { it.edgeType == EdgeType.PARALLEL }

        when {
            hasLoopBackEdges -> {
                // Loop back scenario: Use edge prioritization to ensure conditional entries fire
                // before loop-backs
                logger.info("🔄 Loop control detected: Using edge prioritization")
                evaluateEdgesWithPrioritization(node, aggregate, state)
            }
            hasParallelEdges -> {
                // Parallel execution scenario: Evaluate all eligible edges simultaneously
                logger.info("⚡ Parallel execution: Evaluating all eligible edges")
                evaluateAllEligibleEdges(node, aggregate, state)
            }
            else -> {
                // Sequential execution: Evaluate all eligible edges (original behavior)
                logger.info("➡️ Sequential execution: Evaluating all eligible edges")
                evaluateAllEligibleEdges(node, aggregate, state)
            }
        }
    }

    private fun evaluateEdgesWithPrioritization(
        node: Node<INPUT, AGGREGATE, EVENT>,
        aggregate: AGGREGATE,
        state: ControllerState<AGGREGATE>,
    ) {
        // Check if there are any conditional entry edges (nested loops/branches)
        val hasConditionalEntry = node.children.any { it.edgeType == EdgeType.CONDITIONAL_ENTRY }

        // Sort edges by priority:
        // If CONDITIONAL_ENTRY edges exist:
        //   1. CONDITIONAL_ENTRY (highest) - enter nested loops/branches
        //   2. SEQUENTIAL/PARALLEL (middle) - normal flow
        //   3. LOOP_BACK (lowest) - return to loop start
        // If NO CONDITIONAL_ENTRY edges:
        //   1. LOOP_BACK (highest) - continue looping
        //   2. SEQUENTIAL/PARALLEL (middle) - exit loop
        val sortedEdges =
            node.children.sortedWith { edge1, edge2 ->
                val priority1 =
                    if (hasConditionalEntry) {
                        when (edge1.edgeType) {
                            EdgeType.CONDITIONAL_ENTRY -> 0
                            EdgeType.SEQUENTIAL -> 1
                            EdgeType.PARALLEL -> 1
                            EdgeType.LOOP_BACK -> 2
                        }
                    } else {
                        when (edge1.edgeType) {
                            EdgeType.LOOP_BACK -> 0
                            EdgeType.SEQUENTIAL -> 1
                            EdgeType.PARALLEL -> 1
                            EdgeType.CONDITIONAL_ENTRY -> 0 // Shouldn't happen
                        }
                    }
                val priority2 =
                    if (hasConditionalEntry) {
                        when (edge2.edgeType) {
                            EdgeType.CONDITIONAL_ENTRY -> 0
                            EdgeType.SEQUENTIAL -> 1
                            EdgeType.PARALLEL -> 1
                            EdgeType.LOOP_BACK -> 2
                        }
                    } else {
                        when (edge2.edgeType) {
                            EdgeType.LOOP_BACK -> 0
                            EdgeType.SEQUENTIAL -> 1
                            EdgeType.PARALLEL -> 1
                            EdgeType.CONDITIONAL_ENTRY -> 0
                        }
                    }
                when {
                    priority1 != priority2 -> priority1.compareTo(priority2)
                    else ->
                        edge1.target.nodeId.compareTo(
                            edge2.target.nodeId
                        ) // Secondary sort by node ID
                }
            }

        logger.info(
            "Edge evaluation order: ${sortedEdges.map { "${it.target.nodeId}(${it.edgeType})" }}"
        )

        // Evaluate edges in priority order, stopping at the first successful match
        for (edge in sortedEdges) {
            if (evaluateSingleEdge(node, edge, aggregate, state)) {
                logger.info(
                    "🎯 Edge prioritization: Stopping after successful edge to [${edge.target.nodeId}]"
                )
                return
            }
        }

        logger.error("🔍 No eligible edges found for [${node.nodeId}]")
    }

    private fun evaluateAllEligibleEdges(
        node: Node<INPUT, AGGREGATE, EVENT>,
        aggregate: AGGREGATE,
        state: ControllerState<AGGREGATE>,
    ) {
        // Original behavior: evaluate all edges independently
        var anyEdgeSucceeded = false

        node.children.forEach { edge ->
            if (evaluateSingleEdge(node, edge, aggregate, state)) {
                anyEdgeSucceeded = true
            }
        }

        if (!anyEdgeSucceeded) {
            logger.info("🔍 No eligible edges found for [${node.nodeId}]")
        }
    }

    private fun evaluateSingleEdge(
        node: Node<INPUT, AGGREGATE, EVENT>,
        edge: Edge<INPUT, AGGREGATE, EVENT>,
        aggregate: AGGREGATE,
        state: ControllerState<AGGREGATE>,
    ): Boolean {
        val childId = edge.target.nodeId

        if (state.cancelled) {
            logger.info("🛑 Skipping edge [${node.nodeId}] → [$childId] due to cancellation")
            return false
        }
        if (state.cleanupInProgress) {
            logger.info("🧹 Skipping edge [${node.nodeId}] → [$childId] due to cleanup in progress")
            return false
        }
        if (edge.stopLoopIf?.invoke(aggregate) == true) {
            logger.info("🔁 Loop stop: skipping edge [${node.nodeId}]  → $childId")
            return false
        }
        if (edge.condition?.invoke(aggregate) == false) {
            logger.info("🚫 Condition failed [${node.nodeId}]  → $childId")
            return false
        }

        val needed = if (edge.joinFromAny) 1 else parentCountMap[childId] ?: 1
        val seen = (state.completionCount[childId] ?: 0) + 1
        state.completionCount[childId] = seen

        if (edge.joinFromAny || seen >= needed) {
            state.completionCount.remove(childId)
            controllerPublisher.publishNodeStartedEvent(childId)
            state.currentRunningNodes.add(childId)
            send(context.inputNodeAddress(childId), aggregate)
            logger.info(
                "➡️ Sent FROM [${node.nodeId}] → [$childId] (joinFrom${if (edge.joinFromAny) "ANY" else "ALL"})"
            )
            return true
        } else {
            logger.info("⏳ Waiting $seen/$needed parents for [$childId]")
            return false
        }
    }

    fun finishWorkflow(
        success: Boolean = false,
        cancelled: Boolean = false,
        fromNode: String? = null,
        state: ControllerState<AGGREGATE>,
        tidyUp: () -> Unit,
    ) {
        when {
            success -> controllerPublisher.publishWorkflowCompletedEvent()
            cancelled ->
                controllerPublisher.publishWorkflowCancelledEvent(
                    state.cancellationReason ?: "unknown",
                    forced = false,
                    fromNode,
                )
            else -> error("Invalid workflow finish state")
        }
        tidyUp()
    }

    private fun handleForceCancellation(
        reason: String,
        state: ControllerState<AGGREGATE>,
        tidyUp: () -> Unit,
    ) {
        controllerPublisher.publishWorkflowCancelledEvent(
            reason,
            forced = true,
            state.currentRunningNodes.firstOrNull(),
        )
        tidyUp()
    }

    private fun handleGracefulCancellation(reason: String, state: ControllerState<AGGREGATE>) {
        logger.info(
            "🕐 Graceful cancellation in progress - current nodes: ${state.currentRunningNodes.joinToString()}"
        )
    }

    fun shouldFinishWorkflow(
        node: Node<INPUT, AGGREGATE, EVENT>,
        state: ControllerState<AGGREGATE>,
    ): Boolean {
        val isTerminalNode = node.nodeId in terminalNodeIds && state.terminalDone.add(node.nodeId)
        return isTerminalNode && state.terminalDone.containsAll(terminalNodeIds)
    }

    fun isTerminalNode(node: Node<INPUT, AGGREGATE, EVENT>): Boolean {
        return node.nodeId in terminalNodeIds
    }

    fun logTerminalProgress(nodeId: String, state: ControllerState<AGGREGATE>) {
        logger.info(
            "✅ Terminal [$nodeId] done (${state.terminalDone.size}/${terminalNodeIds.size})"
        )
    }
}
