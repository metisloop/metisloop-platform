package metisloop.workflow.controller

import com.google.protobuf.GeneratedMessage
import io.vertx.core.eventbus.Message
import java.util.*
import metisloop.shared.lib.verticle.VerticleDeployer
import metisloop.workflow.controller.publisher.ControllerPublisher
import metisloop.workflow.domain.Domain
import metisloop.workflow.domain.NodeResult
import metisloop.workflow.domain.NodeResult.NodeError
import metisloop.workflow.graph.Node
import metisloop.workflow.graph.WorkflowGraph

class ControllerResultHandler<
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
    private val errorNode = workflowGraph.errorNode

    private val nodeIdToNode: Map<String, Node<INPUT, AGGREGATE, EVENT>> =
        (nodes + listOfNotNull(errorNode)).associateBy { it.nodeId }

    fun handle(
        msg: Message<NodeResult>,
        state: ControllerState<AGGREGATE>,
        router: ControllerRouter<INPUT, AGGREGATE, EVENT>,
        deployedVerticles: VerticleDeployer.DeployedVerticles,
        tidyUp: (VerticleDeployer.DeployedVerticles) -> Unit,
    ) {
        val result = msg.body()
        val domain = context.domain
        val nodeId = result.nodeId
        logInfo("📩 Result message received from node [$nodeId]")

        val node = nodeIdToNode[nodeId] ?: error("Unknown node ID: $nodeId")

        val newAggregate =
            result.eventsList
                .map { domain.unpackEvent(it) }
                .onEach { logInfo("Event Produced : $it") }
                .fold(state.latestAggregate!!) { agg, event -> domain.applyEvent(agg, event) }

        state.latestAggregate = newAggregate

        when (result.nodeResultType) {
            NodeResult.NodeResultType.NODE_RESULT_PROCESSED -> {
                handleNodeProcessed(node, result, domain, state, router, deployedVerticles, tidyUp)
            }

            NodeResult.NodeResultType.NODE_RESULT_INPUT_REQUESTED -> {
                handleNodeInputRequested(node, result, domain, state)
            }
            else -> {
                error("Unknown node result type: ${result.nodeResultType}")
            }
        }
    }

    private fun handleNodeInputRequested(
        node: Node<INPUT, AGGREGATE, EVENT>,
        result: NodeResult,
        codec: Domain<INPUT, AGGREGATE, EVENT>,
        state: ControllerState<AGGREGATE>,
    ) {
        val eventId = UUID.randomUUID().toString()
        state.pendingInputEvents[eventId] = context.inputNodeAddress(node.nodeId)
        logInfo("📬 Input Requested from [${node.nodeId}] with event id: [$eventId]")
        controllerPublisher.publishNodeInputRequested(node.nodeId, eventId, result.eventsList)
    }

    private fun handleNodeProcessed(
        node: Node<INPUT, AGGREGATE, EVENT>,
        result: NodeResult,
        codec: Domain<INPUT, AGGREGATE, EVENT>,
        state: ControllerState<AGGREGATE>,
        router: ControllerRouter<INPUT, AGGREGATE, EVENT>,
        deployedVerticles: VerticleDeployer.DeployedVerticles,
        tidyUp: (VerticleDeployer.DeployedVerticles) -> Unit,
    ) {
        logInfo("📬 Result from [${node.nodeId}]")
        controllerPublisher.publishNodeFlowEvents(node.nodeId, result.eventsList)
        state.currentRunningNodes.remove(node.nodeId)
        val aggregate = state.latestAggregate!!

        if (result.hasError()) {
            handleNodeError(node.nodeId, aggregate, result.error, state, deployedVerticles, tidyUp)
            return
        }

        controllerPublisher.publishNodeCompletedEvent(node.nodeId)

        if (node == errorNode) {
            router.finishWorkflow(
                success = true,
                state = state,
                deployedVerticles = deployedVerticles,
                tidyUp = tidyUp,
            )
            return
        }

        if (state.cancelled) {
            router.finishWorkflow(
                cancelled = true,
                fromNode = node.nodeId,
                state = state,
                deployedVerticles = deployedVerticles,
                tidyUp = tidyUp,
            )
            return
        }

        val shouldFinish = router.shouldFinishWorkflow(node, state)

        if (shouldFinish) {
            state.cleanupInProgress = true
            router.logTerminalProgress(node.nodeId, state)
            if (state.cancelled) {
                router.finishWorkflow(
                    cancelled = true,
                    fromNode = node.nodeId,
                    state = state,
                    deployedVerticles = deployedVerticles,
                    tidyUp = tidyUp,
                )
            } else {
                router.finishWorkflow(
                    success = true,
                    state = state,
                    deployedVerticles = deployedVerticles,
                    tidyUp = tidyUp,
                )
            }
        } else {
            router.routeChildren(node, aggregate, state)

            if (router.isTerminalNode(node)) {
                router.logTerminalProgress(node.nodeId, state)
            }
        }
    }

    private fun handleNodeError(
        failedNodeId: String,
        aggregate: AGGREGATE,
        error: NodeError,
        state: ControllerState<AGGREGATE>,
        deployedVerticles: VerticleDeployer.DeployedVerticles,
        tidyUp: (VerticleDeployer.DeployedVerticles) -> Unit,
    ) {
        logInfo("🚨 Error in node [$failedNodeId]: ${error.errorMessage}")
        controllerPublisher.publishNodeFailedEvent(failedNodeId, error.errorMessage)

        when {
            errorNode != null && !state.cancelled -> {
                logInfo("🔄 Routing to error node [${errorNode.nodeId}]")
                controllerPublisher.publishNodeStartedEvent(errorNode.nodeId)
                state.currentRunningNodes.add(errorNode.nodeId)
                send(context.inputNodeAddress(errorNode.nodeId), aggregate)
            }
            state.cancelled -> {
                logInfo("🛑 Error occurred in cancelled workflow - terminating")
                controllerPublisher.publishWorkflowCancelledEvent(
                    state.cancellationReason ?: "unknown",
                    forced = false,
                    failedNodeId,
                )
                tidyUp(deployedVerticles)
            }
            else -> {
                logInfo("❌ No error node defined - workflow failed")
                controllerPublisher.publishWorkflowFailedEvent(failedNodeId, error)
                tidyUp(deployedVerticles)
            }
        }
    }
}
