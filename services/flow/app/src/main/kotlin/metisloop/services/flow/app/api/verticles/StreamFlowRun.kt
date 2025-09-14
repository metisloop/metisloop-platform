package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.flow.api.FlowRunEventKt
import metisloop.services.flow.api.StreamFlowRunRequest
import metisloop.services.flow.api.flowRunEvent
import metisloop.services.flow.app.FlowConst.VerticleAddress
import metisloop.services.flow.app.FlowContext
import metisloop.shared.lib.patterns.STREAM_REPLY_ADDRESS
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.flows.shared.FlowRegistry

@Suppress("unused")
class StreamFlowRunVerticle(val flowRegistry: FlowRegistry, private val flowContext: FlowContext) :
    BaseVerticle() {

    private val flowRunEventsDao = flowContext.daoFactory.createFlowRunEventsDao()
    private val openSessions = mutableMapOf<String, SessionState>()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(VerticleAddress.STREAM_FLOW_EVENTS_ADDRESS)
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

        openSessions[runId]?.let { session ->
            // Handle gaps
            var expected = session.lastSentSequenceNumber + 1
            while (sequenceNumber > expected) {
                logWarn("Sequence gap for run $runId: expected $expected, got $sequenceNumber")
                val missingEvents = fetchMissingEvents(runId, expected, sequenceNumber - 1)
                missingEvents.forEach { sendEvent(session, it) }
                expected = session.lastSentSequenceNumber + 1
            }

            // Deliver the actual event
            sendEvent(session, event)
        }

        // Cleanup on completion
        if (event.hasLifecycleEvent()) {
            val lifecycle = event.lifecycleEvent
            if (lifecycle.hasFlowCompleted() || lifecycle.hasFlowFailed()) {
                logInfo("Workflow run completed for $runId. Cleaning up.")
                openSessions.remove(runId)
            }
        }
    }

    @MessageHandler
    fun onStreamEventsRequest(message: Message<StreamFlowRunRequest>) {
        val request = message.body()
        val streamAddress = message.headers()[STREAM_REPLY_ADDRESS]
        val runId = request.runId

        logInfo("Received request to stream run $runId → $streamAddress")

        val storedEvents = flowRunEventsDao.findByRunIdWithEvents(runId)
        logInfo("Found ${storedEvents.size} events for run $runId")

        val session = SessionState(streamAddress, 0)
        storedEvents.forEach { record ->
            record.event?.let { bytes ->
                val controllerEvent = ControllerEvent.parseFrom(bytes)
                sendEvent(session, controllerEvent)
            }
        }

        openSessions[runId] = session
        logInfo(
            "Streamed ${storedEvents.size} events for run $runId, last sequence: ${session.lastSentSequenceNumber}"
        )
    }

    private fun fetchMissingEvents(runId: String, from: Int, to: Int): List<ControllerEvent> {
        logInfo("Fetching missing events for run $runId: $from..$to")
        return flowRunEventsDao
            .findByRunIdAfterSequence(runId, from - 1)
            .filter { it.sequenceNumber!! in from..to }
            .sortedBy { it.sequenceNumber }
            .mapNotNull { record -> ControllerEvent.parseFrom(record.event) }
            .also { logInfo("Fetched ${it.size} missing events for run $runId") }
    }

    private fun sendEvent(session: SessionState, controllerEvent: ControllerEvent): Int {
        val seq = controllerEvent.sequenceNumber
        if (seq <= session.lastSentSequenceNumber) {
            logWarn(
                "Skipping duplicate/out-of-order event seq=$seq (last sent=${session.lastSentSequenceNumber})"
            )
            return session.lastSentSequenceNumber
        }
        val flowEvent = asFlowRunEvent(controllerEvent)
        send(session.streamAddress, flowEvent)
        session.lastSentSequenceNumber = seq
        return seq
    }

    private fun asFlowRunEvent(controllerEvent: ControllerEvent): FlowRunEvent = flowRunEvent {
        this.metadata =
            FlowRunEventKt.metadata {
                this.flowName = controllerEvent.flowName
                this.flowId = controllerEvent.flowId
                this.runId = controllerEvent.runId
                this.createdAt = controllerEvent.timestamp
            }
        if (controllerEvent.hasLifecycleEvent())
            this.lifecycleEvent = controllerEvent.lifecycleEvent
        if (controllerEvent.hasFlowEvent()) this.flowEvent = controllerEvent.flowEvent
    }
}

data class SessionState(val streamAddress: String, var lastSentSequenceNumber: Int = 0)
