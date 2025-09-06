package metisloop.workflow.controller.workflow

import java.time.OffsetDateTime
import java.util.concurrent.atomic.AtomicInteger
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.proto.ProtoEnvelope
import metisloop.workflow.LifecycleEvent
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.controller.NodeResult
import metisloop.workflow.flowCancelled
import metisloop.workflow.flowCompleted
import metisloop.workflow.flowFailed
import metisloop.workflow.flowStarted
import metisloop.workflow.nodeCompleted
import metisloop.workflow.nodeFailed
import metisloop.workflow.nodeInputReceived
import metisloop.workflow.nodeInputRequested
import metisloop.workflow.nodeStarted

class WorkflowPublisher(
    private val workflowName: String,
    private val workflowId: String,
    private val runId: String,
    private val publish: (ControllerEvent) -> Unit,
) {

    private val stepCounter = AtomicInteger(0)

    fun publishWorkflowStartedEvent() = publishLifecycleEvent { it.flowStarted = flowStarted {} }

    fun publishNodeStartedEvent(nodeId: String) = publishLifecycleEvent {
        it.nodeStarted = nodeStarted { this.nodeId = nodeId }
    }

    fun publishNodeInputRequested(
        nodeId: String,
        inputId: String,
        flowEvents: List<ProtoEnvelope>,
    ) {
        flowEvents.forEach { publishFlowEvent(it) }
        publishLifecycleEvent {
            it.nodeInputRequested = nodeInputRequested {
                this.nodeId = nodeId
                this.inputId = inputId
            }
        }
    }

    fun publishNodeInputReceived(nodeId: String, inputId: String, inputReceived: ProtoEnvelope) =
        publishLifecycleEvent {
            it.nodeInputReceived = nodeInputReceived {
                this.nodeId = nodeId
                this.inputId = inputId
                this.inputReceived = inputReceived
            }
        }

    fun publishNodeFlowEvents(nodeId: String, flowEvents: List<ProtoEnvelope>) =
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

    private fun publishFlowEvent(flowEvent: ProtoEnvelope) = publishControllerEvent {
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
                .setFlowName(workflowName)
                .setFlowId(workflowId)
                .setRunId(runId)
                .setTimestamp(OffsetDateTime.now().asProtoTimestamp())
        enrich(builder)
        publish(builder.build())
    }
}
