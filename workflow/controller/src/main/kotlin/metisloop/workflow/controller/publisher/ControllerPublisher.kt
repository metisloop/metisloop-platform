package metisloop.workflow.controller.publisher

import java.time.OffsetDateTime
import java.util.concurrent.atomic.AtomicInteger
import metisloop.shared.api.ProtoEnvelope
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.controller.NodeResult
import metisloop.workflow.graph.v1.LifecycleEvent
import metisloop.workflow.graph.v1.flowCancelled
import metisloop.workflow.graph.v1.flowCompleted
import metisloop.workflow.graph.v1.flowFailed
import metisloop.workflow.graph.v1.flowStarted
import metisloop.workflow.graph.v1.nodeCompleted
import metisloop.workflow.graph.v1.nodeFailed
import metisloop.workflow.graph.v1.nodeInputReceived
import metisloop.workflow.graph.v1.nodeInputRequested
import metisloop.workflow.graph.v1.nodeStarted

class ControllerPublisher(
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
