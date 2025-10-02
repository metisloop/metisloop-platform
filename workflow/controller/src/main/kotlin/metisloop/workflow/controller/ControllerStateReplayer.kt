package metisloop.workflow.controller

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.Domain
import org.slf4j.LoggerFactory

class ControllerStateReplayer<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    private val domain: Domain<INPUT, AGGREGATE, EVENT>,
    private val context: ControllerContext<INPUT, AGGREGATE, EVENT>,
    private val currentState: ControllerState<AGGREGATE>,
) {

    private val logger = LoggerFactory.getLogger(this::class.java)

    fun replay(controllerEvent: ControllerEvent) {
        logger.info("🔄 Rebuilding controller state")

        currentState.eventSequenceNumber.set(controllerEvent.sequenceNumber)

        var currentAggregate = currentState.latestAggregate ?: domain.createEmptyAggregate()

        when {
            controllerEvent.hasLifecycleEvent() -> {
                val lifecycleEvent = controllerEvent.lifecycleEvent

                when {
                    lifecycleEvent.hasFlowStarted() -> {
                        logger.debug("Replaying: FlowStarted")
                        currentAggregate = domain.createEmptyAggregate()
                    }

                    lifecycleEvent.hasNodeStarted() -> {
                        val nodeId = lifecycleEvent.nodeStarted.nodeId
                        logger.debug("Replaying: NodeStarted [$nodeId]")
                    }

                    lifecycleEvent.hasNodeInputRequested() -> {
                        val nodeId = lifecycleEvent.nodeInputRequested.nodeId
                        val inputId = lifecycleEvent.nodeInputRequested.inputId
                        logger.debug(
                            "Replaying: NodeInputRequested [$nodeId] with inputId [$inputId]"
                        )

                        // Rebuild pendingInputEvents map
                        currentState.pendingInputEvents[inputId] = context.inputNodeAddress(nodeId)

                        // Apply flow events from input request
                        lifecycleEvent.nodeInputRequested.flowEventsList.forEach { protoBytes ->
                            val event = domain.unpackEvent(protoBytes)
                            currentAggregate = domain.applyEvent(currentAggregate, event)
                        }
                    }

                    lifecycleEvent.hasNodeInputReceived() -> {
                        val nodeId = lifecycleEvent.nodeInputReceived.nodeId
                        val inputId = lifecycleEvent.nodeInputReceived.inputId
                        logger.debug(
                            "Replaying: NodeInputReceived [$nodeId] with inputId [$inputId]"
                        )

                        // Remove from pending inputs if it was there
                        currentState.pendingInputEvents.remove(inputId)
                    }

                    lifecycleEvent.hasNodeCompleted() -> {
                        val nodeCompleted = lifecycleEvent.nodeCompleted
                        val nodeId = nodeCompleted.nodeId
                        logger.debug("Replaying: NodeCompleted [$nodeId]")
                        // Track terminal nodes
                        currentState.terminalDone.add(nodeId)
                        currentState.nodeStepNumber.set(nodeCompleted.stepNumber)
                    }

                    lifecycleEvent.hasNodeFailed() -> {
                        val nodeFailed = lifecycleEvent.nodeFailed
                        val nodeId = nodeFailed.nodeId
                        logger.debug("Replaying: NodeFailed [$nodeId]")
                        currentState.nodeStepNumber.set(nodeFailed.stepNumber)
                    }

                    lifecycleEvent.hasFlowCompleted() -> {
                        logger.debug("Replaying: FlowCompleted")
                    }

                    lifecycleEvent.hasFlowFailed() -> {
                        logger.debug("Replaying: FlowFailed")
                    }

                    lifecycleEvent.hasFlowCancelled() -> {
                        logger.debug("Replaying: FlowCancelled")
                        currentState.cancelled = true
                        currentState.cancellationReason = lifecycleEvent.flowCancelled.reason
                    }
                }
            }

            controllerEvent.hasFlowEvent() -> {
                logger.debug("Replaying: FlowEvent")
                val event = domain.unpackEvent(controllerEvent.flowEvent)
                currentAggregate = domain.applyEvent(currentAggregate, event)
            }
        }

        currentState.latestAggregate = currentAggregate
    }
}
