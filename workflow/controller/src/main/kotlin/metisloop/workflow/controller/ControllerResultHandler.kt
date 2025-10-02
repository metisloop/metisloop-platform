package metisloop.workflow.controller

import com.google.protobuf.GeneratedMessage
import io.vertx.core.eventbus.Message
import java.util.*
import metisloop.workflow.controller.publisher.ControllerPublisher
import metisloop.workflow.domain.NodeResult
import metisloop.workflow.domain.NodeResult.NodeError
import metisloop.workflow.graph.Node
import metisloop.workflow.graph.WorkflowGraph
import org.slf4j.LoggerFactory

class ControllerResultHandler<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    private val workflowGraph: WorkflowGraph<INPUT, AGGREGATE, EVENT>,
    private val context: ControllerContext<INPUT, AGGREGATE, EVENT>,
    private val state: ControllerState<AGGREGATE>,
    private val router: ControllerRouter<INPUT, AGGREGATE, EVENT>,
    private val controllerPublisher: ControllerPublisher,
    private val send: (String, GeneratedMessage) -> Unit,
) {

    private val logger = LoggerFactory.getLogger(this::class.java)

    private val nodes = workflowGraph.nodes
    private val errorNode = workflowGraph.errorNode

    private val nodeIdToNode: Map<String, Node<INPUT, AGGREGATE, EVENT>> =
        (nodes + listOfNotNull(errorNode)).associateBy { it.nodeId }

    fun handle(msg: Message<NodeResult>, tidyUp: () -> Unit) {
        val result = msg.body()
        val domain = context.domain
        val nodeId = result.nodeId
        logger.info("📩 Result message received from node [$nodeId]")

        val node = nodeIdToNode[nodeId] ?: error("Unknown node ID: $nodeId")

        val newAggregate =
            result.eventsList
                .map { domain.unpackEvent(it) }
                .onEach { logger.info("Event Produced : $it") }
                .fold(state.latestAggregate!!) { agg, event -> domain.applyEvent(agg, event) }

        state.latestAggregate = newAggregate

        when (result.nodeResultType) {
            NodeResult.NodeResultType.NODE_RESULT_PROCESSED -> {
                handleNodeProcessed(node, result, state, router, tidyUp)
            }

            NodeResult.NodeResultType.NODE_RESULT_INPUT_REQUESTED -> {
                handleNodeInputRequested(node, result, state, tidyUp)
            }
            else -> {
                error("Unknown node result type: ${result.nodeResultType}")
            }
        }
    }

    private fun handleNodeInputRequested(
        node: Node<INPUT, AGGREGATE, EVENT>,
        result: NodeResult,
        state: ControllerState<AGGREGATE>,
        tidyUp: () -> Unit,
    ) {
        val eventId = UUID.randomUUID().toString()
        state.pendingInputEvents[eventId] = context.inputNodeAddress(node.nodeId)
        logger.info("📬 Input Requested from [${node.nodeId}] with event id: [$eventId]")
        controllerPublisher.publishNodeInputRequested(node.nodeId, eventId, result.eventsList)

        if (context.hibernateEnabled) {
            logger.info(
                "💤 Entering hibernation - shutting down controller and nodes until input is received"
            )
            controllerPublisher.publishFlowSuspendedEvent(
                "Input requested from node ${node.nodeId}"
            )
            tidyUp()
        } else {
            logger.info("⏸️  Input requested - hibernation disabled, controller remains active")
        }
    }

    private fun handleNodeProcessed(
        node: Node<INPUT, AGGREGATE, EVENT>,
        result: NodeResult,
        state: ControllerState<AGGREGATE>,
        router: ControllerRouter<INPUT, AGGREGATE, EVENT>,
        tidyUp: () -> Unit,
    ) {
        logger.info("📬 Result from [${node.nodeId}]")
        controllerPublisher.publishNodeFlowEvents(node.nodeId, result.eventsList)
        state.currentRunningNodes.remove(node.nodeId)
        val aggregate = state.latestAggregate!!

        if (result.hasError()) {
            handleNodeError(node.nodeId, aggregate, result.error, state, tidyUp)
            return
        }

        controllerPublisher.publishNodeCompletedEvent(node.nodeId)

        if (node == errorNode) {
            router.finishWorkflow(success = true, state = state, tidyUp = tidyUp)
            return
        }

        if (state.cancelled) {
            router.finishWorkflow(
                cancelled = true,
                fromNode = node.nodeId,
                state = state,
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
                    tidyUp = tidyUp,
                )
            } else {
                router.finishWorkflow(success = true, state = state, tidyUp = tidyUp)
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
        tidyUp: () -> Unit,
    ) {
        logger.info("🚨 Error in node [$failedNodeId]: ${error.errorMessage}")
        controllerPublisher.publishNodeFailedEvent(failedNodeId, error.errorMessage)

        when {
            errorNode != null && !state.cancelled -> {
                logger.info("🔄 Routing to error node [${errorNode.nodeId}]")
                controllerPublisher.publishNodeStartedEvent(errorNode.nodeId)
                state.currentRunningNodes.add(errorNode.nodeId)
                send(context.inputNodeAddress(errorNode.nodeId), aggregate)
            }
            state.cancelled -> {
                logger.info("🛑 Error occurred in cancelled workflow - terminating")
                controllerPublisher.publishWorkflowCancelledEvent(
                    state.cancellationReason ?: "unknown",
                    forced = false,
                    failedNodeId,
                )
                tidyUp()
            }
            else -> {
                logger.info("❌ No error node defined - workflow failed")
                controllerPublisher.publishWorkflowFailedEvent(failedNodeId, error)
                tidyUp()
            }
        }
    }
}
