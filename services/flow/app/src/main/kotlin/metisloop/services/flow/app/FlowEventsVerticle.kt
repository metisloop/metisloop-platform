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
class FlowEventsVerticle(val flowRegistry: FlowRegistry, private val flowContext: FlowContext) :
    BaseVerticle() {

    private val flowRunEventsDao = flowContext.daoFactory.createFlowRunEventsDao()
    private val openSessions = mutableMapOf<String, String>()

    override fun resolveAddress(config: JsonObject): String {
        return FlowConst.VerticleAddress.WORKFLOW_EVENTS_ADDRESS
    }

    @MessageHandler
    fun onControllerEvent(message: Message<ControllerEvent>) {
        val event = message.body()
        val runId = event.runId

        // Persist the controller event to the database
        try {
            val eventBytes = event.toByteArray()
            flowRunEventsDao.insert(runId, eventBytes)
            logInfo("Persisted controller event for run $runId")
        } catch (e: Exception) {
            logError("Failed to persist controller event for run $runId: ${e.message}", e)
        }

        // Send to any open streaming sessions
        openSessions[runId]?.let { replyTo -> send(replyTo, asFlowRunEvent(event)) }

        // Cleanup on completion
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

        // Retrieve stored events from database and stream them
        try {
            val storedEvents = flowRunEventsDao.findByRunIdWithEvents(runId)
            logInfo("Found ${storedEvents.size} for run id ${request.runId}")
            storedEvents.forEach { eventRecord ->
                eventRecord.event?.let { eventBytes ->
                    try {
                        val controllerEvent = ControllerEvent.parseFrom(eventBytes)
                        send(streamAddress, asFlowRunEvent(controllerEvent))
                    } catch (e: Exception) {
                        logError("Failed to parse stored event for run $runId: ${e.message}", e)
                    }
                }
            }
            logInfo("Streamed ${storedEvents.size} stored events for run $runId")
        } catch (e: Exception) {
            logError("Failed to retrieve stored events for run $runId: ${e.message}", e)
        }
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
