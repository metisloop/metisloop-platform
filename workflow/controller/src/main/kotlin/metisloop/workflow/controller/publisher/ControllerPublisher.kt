package metisloop.workflow.controller.publisher

import com.google.protobuf.GeneratedMessage
import java.time.OffsetDateTime
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.proto.ProtoBytes
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.controller.ControllerState
import metisloop.workflow.domain.LifecycleEvent
import metisloop.workflow.domain.NodeResult
import metisloop.workflow.domain.flowCancelled
import metisloop.workflow.domain.flowCompleted
import metisloop.workflow.domain.flowFailed
import metisloop.workflow.domain.flowResumed
import metisloop.workflow.domain.flowStarted
import metisloop.workflow.domain.flowSuspended
import metisloop.workflow.domain.nodeCompleted
import metisloop.workflow.domain.nodeFailed
import metisloop.workflow.domain.nodeInputReceived
import metisloop.workflow.domain.nodeInputRequested
import metisloop.workflow.domain.nodeStarted
import org.slf4j.LoggerFactory

class ControllerPublisher(
    private val context: ControllerContext<*, *, *>,
    private val state: ControllerState<*>,
    private val publish: (String, GeneratedMessage) -> Unit,
) {

    private val logger = LoggerFactory.getLogger(this::class.java)

    fun publishWorkflowStartedEvent() = publishLifecycleEvent { it.flowStarted = flowStarted {} }

    fun publishNodeStartedEvent(nodeId: String) = publishLifecycleEvent {
        it.nodeStarted = nodeStarted { this.nodeId = nodeId }
    }

    fun publishNodeInputRequested(nodeId: String, inputId: String, flowEvents: List<ProtoBytes>) {
        flowEvents.forEach { publishFlowEvent(it) }
        publishLifecycleEvent {
            it.nodeInputRequested = nodeInputRequested {
                this.nodeId = nodeId
                this.inputId = inputId
            }
        }
    }

    fun publishNodeInputReceived(nodeId: String, inputId: String, inputReceived: ProtoBytes) =
        publishLifecycleEvent {
            it.nodeInputReceived = nodeInputReceived {
                this.nodeId = nodeId
                this.inputId = inputId
                this.inputReceived = inputReceived
            }
        }

    fun publishNodeFlowEvents(nodeId: String, flowEvents: List<ProtoBytes>) =
        flowEvents.forEach { publishFlowEvent(it) }

    fun publishNodeCompletedEvent(nodeId: String) = publishLifecycleEvent {
        it.nodeCompleted = nodeCompleted {
            this.nodeId = nodeId
            this.stepNumber = state.nodeStepNumber.incrementAndGet()
        }
    }

    fun publishNodeFailedEvent(nodeId: String, errorMessage: String) = publishLifecycleEvent {
        it.nodeFailed = nodeFailed {
            this.nodeId = nodeId
            this.stepNumber = state.nodeStepNumber.incrementAndGet()
            this.errorMessage = errorMessage
        }
    }

    fun publishWorkflowCompletedEvent() = publishLifecycleEvent {
        it.flowCompleted = flowCompleted { this.totalSteps = state.nodeStepNumber.get() }
    }

    fun publishWorkflowFailedEvent(failedNodeId: String, error: NodeResult.NodeError) =
        publishLifecycleEvent {
            it.flowFailed = flowFailed {
                this.failedNodeId = failedNodeId
                this.stepNumber = state.nodeStepNumber.get()
                this.errorMessage = error.errorMessage
            }
        }

    fun publishWorkflowCancelledEvent(
        reason: String,
        forced: Boolean,
        cancelledNodeId: String? = null,
    ) = publishLifecycleEvent {
        it.flowCancelled = flowCancelled {
            this.stepNumber = state.nodeStepNumber.get()
            this.reason = reason
            this.forced = forced
            cancelledNodeId?.let { this.cancelledNodeId = it }
        }
    }

    fun publishFlowResumedEvent() = publishLifecycleEvent { it.flowResumed = flowResumed {} }

    fun publishFlowSuspendedEvent(reason: String) = publishLifecycleEvent {
        it.flowSuspended = flowSuspended { this.reason = reason }
    }

    private fun publishFlowEvent(flowEvent: ProtoBytes) = publishControllerEvent {
        it.flowEvent = flowEvent
    }

    private fun publishLifecycleEvent(enrich: (LifecycleEvent.Builder) -> Unit) =
        publishControllerEvent {
            it.lifecycleEvent =
                LifecycleEvent.newBuilder().also { builder -> enrich(builder) }.build()
        }

    private fun publishControllerEvent(enrich: (ControllerEvent.Builder) -> Unit) {
        val builder =
            ControllerEvent.newBuilder()
                .setFlowName(context.flowName)
                .setFlowId(context.flowId)
                .setRunId(context.runId)
                .setSequenceNumber(state.eventSequenceNumber.incrementAndGet())
                .setTimestamp(OffsetDateTime.now().asProtoTimestamp())
        enrich(builder)
        val controllerEvent = builder.build()
        publish(context.eventAddress, controllerEvent)
        logger.info("Published event with sequence number ${controllerEvent.sequenceNumber}")
    }
}
