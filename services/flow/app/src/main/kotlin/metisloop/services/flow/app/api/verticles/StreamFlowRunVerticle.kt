package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.FlowConst.VerticleAddress
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.flow.api.StreamFlowRunRequest
import metisloop.services.flow.api.flowRunEvent
import metisloop.services.flow.app.FlowContext
import metisloop.shared.lib.patterns.STREAM_REPLY_ADDRESS
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.flows.shared.FlowRegistry

data class SessionState(val streamAddress: String, var lastSequenceNumber: Int = 0)

@Suppress("unused")
class StreamFlowRunVerticle(val flowRegistry: FlowRegistry, private val flowContext: FlowContext) :
    BaseVerticle() {

    private val flowRunEventsDao = flowContext.daoFactory.createFlowRunEventsDao()
    private val openSessions = mutableMapOf<String, SessionState>()

    override fun resolveAddress(config: JsonObject): String {
        return VerticleAddress.STREAM_FLOW_EVENTS_ADDRESS
    }

    override suspend fun onStarted(config: JsonObject) {
        super.onStarted(config)
        subscribeVerticleAddress(VerticleAddress.FLOW_EVENTS_ADDRESS)
    }

    @MessageHandler
    fun onControllerEvent(message: Message<ControllerEvent>) {
        val event = message.body()
        val runId = event.runId
        val sequenceNumber = event.sequenceNumber

        openSessions[runId]?.let { sessionState ->
            // Check for sequence number gap
            var expectedSequence = sessionState.lastSequenceNumber + 1
            while (sequenceNumber > expectedSequence) {
                // Gap detected - fetch missing events from database
                logWarn(
                    "Sequence gap detected for run $runId: expected $expectedSequence, got $sequenceNumber"
                )
                fetchMissingEvents(runId, sessionState, expectedSequence, sequenceNumber - 1)
                expectedSequence = sessionState.lastSequenceNumber + 1
            }

            // Send the current event and update sequence number
            send(sessionState.streamAddress, asFlowRunEvent(event))
            sessionState.lastSequenceNumber = sequenceNumber
        }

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

        // Retrieve stored events from database and stream them
        try {
            val storedEvents = flowRunEventsDao.findByRunIdWithEvents(runId)
            logInfo("Found ${storedEvents.size} for run id ${request.runId}")

            var lastSequenceNumber = 0
            storedEvents.forEach { eventRecord ->
                eventRecord.event?.let { eventBytes ->
                    try {
                        val controllerEvent = ControllerEvent.parseFrom(eventBytes)
                        send(streamAddress, asFlowRunEvent(controllerEvent))
                        lastSequenceNumber = controllerEvent.sequenceNumber
                    } catch (e: Exception) {
                        logError("Failed to parse stored event for run $runId: ${e.message}", e)
                    }
                }
            }

            // Create session state with the last processed sequence number
            openSessions[runId] = SessionState(streamAddress, lastSequenceNumber)
            logInfo(
                "Streamed ${storedEvents.size} stored events for run $runId, last sequence: $lastSequenceNumber"
            )
        } catch (e: Exception) {
            logError("Failed to retrieve stored events for run $runId: ${e.message}", e)
            // Still create session even if we failed to retrieve historical events
            openSessions[runId] = SessionState(streamAddress, 0)
        }
    }

    private fun fetchMissingEvents(
        runId: String,
        sessionState: SessionState,
        fromSequence: Int,
        toSequence: Int,
    ) {
        try {
            logInfo(
                "Fetching missing events for run $runId: sequences $fromSequence to $toSequence"
            )

            // Get missing events by sequence number range
            val missingEvents =
                flowRunEventsDao
                    .findByRunIdAfterSequence(runId, fromSequence - 1)
                    .filter { it.sequenceNumber!! <= toSequence }
                    .sortedBy { it.sequenceNumber }

            missingEvents.forEach { eventRecord ->
                eventRecord.event?.let { eventBytes ->
                    try {
                        val controllerEvent = ControllerEvent.parseFrom(eventBytes)
                        if (controllerEvent.sequenceNumber in fromSequence..toSequence) {
                            send(sessionState.streamAddress, asFlowRunEvent(controllerEvent))
                            sessionState.lastSequenceNumber = controllerEvent.sequenceNumber
                            logInfo(
                                "Sent missing event for run $runId, sequence ${controllerEvent.sequenceNumber}"
                            )
                        }
                    } catch (e: Exception) {
                        logError("Failed to parse missing event for run $runId: ${e.message}", e)
                    }
                }
            }

            logInfo("Successfully fetched ${missingEvents.size} missing events for run $runId")
        } catch (e: Exception) {
            logError("Failed to fetch missing events for run $runId: ${e.message}", e)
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
