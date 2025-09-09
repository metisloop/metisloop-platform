package metisloop.services.flow.app

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.FlowConst
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.flow.api.StreamFlowRunRequest
import metisloop.services.flow.api.flowRunEvent
import metisloop.shared.lib.patterns.STREAM_REPLY_ADDRESS
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.flows.shared.FlowRegistry

@Suppress("unused")
class FlowEventsVerticle(val flowRegistry: FlowRegistry) : BaseVerticle() {

    private val runIdToEvents = mutableMapOf<String, MutableList<ControllerEvent>>()
    private val openSessions = mutableMapOf<String, String>()
    private val runIdToWorkflowId = mutableMapOf<String, String>()
    private val runIdToWorkflowName = mutableMapOf<String, String>()

    override fun resolveAddress(config: JsonObject): String {
        return FlowConst.VerticleAddress.WORKFLOW_EVENTS_ADDRESS
    }

    @MessageHandler
    fun onControllerEvent(message: Message<ControllerEvent>) {
        val event = message.body()
        val runId = event.runId
        runIdToEvents.computeIfAbsent(runId) { mutableListOf() }.add(event)
        openSessions[runId]?.let { replyTo -> send(replyTo, asFlowRunEvent(event)) }
        if (event.hasLifecycleEvent()) {
            val lifecycleEvent = event.lifecycleEvent
            if (lifecycleEvent.hasFlowCompleted() || lifecycleEvent.hasFlowFailed()) {
                logInfo("Workflow run completed for $runId. cleaning up")
                openSessions.remove(runId)
            }
        }
    }

    @MessageHandler
    fun onStreamEventsRequest(message: Message<StreamFlowRunRequest>) {

        val request = message.body()

        val streamAddress = message.headers()[STREAM_REPLY_ADDRESS]

        logInfo("Received request to stream - streaming results to $streamAddress")

        val runId = request.runId
        openSessions[runId] = streamAddress
        runIdToEvents[runId]?.forEach { event -> send(streamAddress, asFlowRunEvent(event)) }
    }

    private fun asFlowRunEvent(controllerEvent: ControllerEvent): FlowRunEvent = flowRunEvent {
        this.flowName = controllerEvent.flowName
        this.flowId = controllerEvent.flowId
        this.runId = controllerEvent.runId
        if (controllerEvent.hasLifecycleEvent()) {
            this.lifecycleEvent = controllerEvent.lifecycleEvent
        }
        if (controllerEvent.hasFlowEvent()) {
            this.flowEvent = controllerEvent.flowEvent
        }
    }
}
