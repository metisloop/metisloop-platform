package metisloop.workflow.controller

import com.google.protobuf.GeneratedMessage
import io.vertx.core.eventbus.Message
import metisloop.shared.lib.verticle.VerticleDeployer
import metisloop.workflow.controller.publisher.ControllerPublisher
import metisloop.workflow.graph.Node
import metisloop.workflow.graph.WorkflowGraph

class ControllerRouter<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    private val context: ControllerContext<INPUT, AGGREGATE, EVENT>,
    private val controllerPublisher: ControllerPublisher,
    private val workflowGraph: WorkflowGraph<INPUT, AGGREGATE, EVENT>,
    private val send: (String, Any) -> Unit,
    private val logInfo: (String) -> Unit,
) {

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

    fun handleStartRequest(
        msg: Message<StartControllerRequest>,
        nodes: List<Node<INPUT, AGGREGATE, EVENT>>,
        state: ControllerState<AGGREGATE>,
    ) {
        if (state.cancelled) {
            logInfo("🛑 Workflow start rejected - already cancelled")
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

        logInfo("⚡️ Start message → $inputAddress")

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

    fun handleCancelRequest(
        msg: Message<CancelControllerRequest>,
        state: ControllerState<AGGREGATE>,
        deployedVerticles: VerticleDeployer.DeployedVerticles,
        tidyUp: (VerticleDeployer.DeployedVerticles) -> Unit,
    ) {
        val request = msg.body()
        val reason = request.reason.takeIf { it.isNotBlank() } ?: "user_requested"

        logInfo(
            "🛑 Cancellation requested for workflow ${context.workflowId} (force=${request.force}, reason=$reason)"
        )

        if (state.cancelled) {
            logInfo("⚠️ Workflow already cancelled")
            msg.reply(CancelControllerResponse.newBuilder().setSuccess(false).build())
            return
        }

        state.cancelled = true
        state.cancellationReason = reason

        if (request.force) {
            logInfo("⚡ Force cancellation - immediate termination")
            handleForceCancellation(reason, state, tidyUp, deployedVerticles)
        } else {
            logInfo("🤝 Graceful cancellation - waiting for current nodes to complete")
            handleGracefulCancellation(reason, state)
        }

        msg.reply(CancelControllerResponse.newBuilder().setSuccess(true).build())
    }

    fun handleInputSubmission(
        msg: Message<SubmitInputControllerRequest>,
        state: ControllerState<AGGREGATE>,
    ) {
        logInfo("Handling SubmitInputControllerRequest message")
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
        logInfo("Submitting input to address: $inputAddress")
        send(inputAddress, input)

        controllerPublisher.publishNodeInputReceived("blag", request.inputId, request.input)

        return msg.reply(submitInputControllerResponse { this.success = true })
    }

    fun routeChildren(
        node: Node<INPUT, AGGREGATE, EVENT>,
        aggregate: AGGREGATE,
        state: ControllerState<AGGREGATE>,
    ) {
        logInfo(
            "Evaluating edges for [${node.nodeId}] with ${node.children.size} children : ${node.children.map { it.target.nodeId }}"
        )
        node.children.forEach { edge ->
            val childId = edge.target.nodeId

            if (state.cancelled) {
                logInfo("🛑 Skipping edge [${node.nodeId}] → [$childId] due to cancellation")
                return@forEach
            }
            if (state.cleanupInProgress) {
                logInfo("🧹 Skipping edge [${node.nodeId}] → [$childId] due to cleanup in progress")
                return@forEach
            }
            if (edge.stopLoopIf?.invoke(aggregate) == true) {
                logInfo("🔁 Loop stop: skipping edge [${node.nodeId}]  → $childId")
                return@forEach
            }
            if (edge.condition?.invoke(aggregate) == false) {
                logInfo("🚫 Condition failed [${node.nodeId}]  → $childId")
                return@forEach
            }

            val needed = if (edge.joinFromAny) 1 else parentCountMap[childId] ?: 1
            val seen = (state.completionCount[childId] ?: 0) + 1
            state.completionCount[childId] = seen

            if (edge.joinFromAny || seen >= needed) {
                state.completionCount.remove(childId)
                controllerPublisher.publishNodeStartedEvent(childId)
                state.currentRunningNodes.add(childId)
                send(context.inputNodeAddress(childId), aggregate)
                logInfo(
                    "➡️ Sent FROM [${node.nodeId}] → [$childId] (joinFrom${if (edge.joinFromAny) "ANY" else "ALL"})"
                )
            } else {
                logInfo("⏳ Waiting $seen/$needed parents for [$childId]")
            }
        }
    }

    fun finishWorkflow(
        success: Boolean = false,
        cancelled: Boolean = false,
        fromNode: String? = null,
        state: ControllerState<AGGREGATE>,
        deployedVerticles: VerticleDeployer.DeployedVerticles,
        tidyUp: (VerticleDeployer.DeployedVerticles) -> Unit,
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
        tidyUp(deployedVerticles)
    }

    private fun handleForceCancellation(
        reason: String,
        state: ControllerState<AGGREGATE>,
        tidyUp: (VerticleDeployer.DeployedVerticles) -> Unit,
        deployedVerticles: VerticleDeployer.DeployedVerticles,
    ) {
        controllerPublisher.publishWorkflowCancelledEvent(
            reason,
            forced = true,
            state.currentRunningNodes.firstOrNull(),
        )
        tidyUp(deployedVerticles)
    }

    private fun handleGracefulCancellation(reason: String, state: ControllerState<AGGREGATE>) {
        logInfo(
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
        logInfo("✅ Terminal [$nodeId] done (${state.terminalDone.size}/${terminalNodeIds.size})")
    }
}
