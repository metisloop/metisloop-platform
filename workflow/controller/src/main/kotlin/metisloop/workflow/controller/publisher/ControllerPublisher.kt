package metisloop.workflow.controller.publisher

import com.google.protobuf.GeneratedMessage
import java.time.OffsetDateTime
import java.util.concurrent.atomic.AtomicInteger
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.proto.ProtoBytes
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.ControllerEvent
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

class ControllerPublisher(
    private val context: ControllerContext<*, *, *>,
    private val publish: (String, GeneratedMessage) -> Unit,
) {

    private val stepCounter = AtomicInteger(0)
    private val sequencerNumber = AtomicInteger(0)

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
            this.stepNumber = stepCounter.incrementAndGet()
        }
    }

    fun publishNodeFailedEvent(nodeId: String, errorMessage: String) = publishLifecycleEvent {
        it.nodeFailed = nodeFailed {
            this.nodeId = nodeId
            this.stepNumber = stepCounter.incrementAndGet()
            this.errorMessage = errorMessage
        }
    }

    fun publishWorkflowCompletedEvent() = publishLifecycleEvent {
        it.flowCompleted = flowCompleted { this.totalSteps = stepCounter.get() }
    }

    fun publishWorkflowFailedEvent(failedNodeId: String, error: NodeResult.NodeError) =
        publishLifecycleEvent {
            it.flowFailed = flowFailed {
                this.failedNodeId = failedNodeId
                this.stepNumber = stepCounter.get()
                this.errorMessage = error.errorMessage
            }
        }

    fun publishWorkflowCancelledEvent(
        reason: String,
        forced: Boolean,
        cancelledNodeId: String? = null,
    ) = publishLifecycleEvent {
        it.flowCancelled = flowCancelled {
            this.stepNumber = stepCounter.get()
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
                .setSequenceNumber(sequencerNumber.incrementAndGet())
                .setTimestamp(OffsetDateTime.now().asProtoTimestamp())
        enrich(builder)
        publish(context.eventAddress, builder.build())
    }
}
