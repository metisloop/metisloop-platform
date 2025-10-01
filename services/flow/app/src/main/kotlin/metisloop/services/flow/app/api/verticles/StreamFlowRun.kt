package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.flow.api.FlowRunEventKt
import metisloop.services.flow.api.StreamFlowRunRequest
import metisloop.services.flow.api.flowRunEvent
import metisloop.services.flow.app.FlowConst.VerticleAddress
import metisloop.services.flow.app.FlowContext
import metisloop.services.flow.db.enums.EventType
import metisloop.services.flow.db.tables.records.FlowRunEventsRecord
import metisloop.shared.lib.SharedConst.BusHeader
import metisloop.shared.lib.UnsubscribeStream
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ProtoBytes
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.controller.controllerEvent
import metisloop.workflow.domain.LifecycleEvent
import metisloop.workflow.flows.shared.FlowRegistry

@Suppress("unused")
class StreamFlowRun(val flowRegistry: FlowRegistry, flowContext: FlowContext) : BaseVerticle() {

    private val flowRunEventsDao = flowContext.daoFactory.createFlowRunEventsDao()
    private val flowRunsDao = flowContext.daoFactory.createFlowRunsDao()
    private val openSessions = mutableMapOf<String, MutableList<SessionState>>()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(VerticleAddress.STREAM_FLOW_EVENTS_ADDRESS)
        add(VerticleAddress.FLOW_EVENTS_ADDRESS)
    }

    @MessageHandler
    fun onControllerEvent(message: Message<ControllerEvent>) {
        val event = message.body()
        val runId = event.runId
        val sequenceNumber = event.sequenceNumber

        openSessions[runId]?.let { sessions ->
            sessions.forEach { session ->
                // Handle gaps
                var expected = session.lastSentSequenceNumber + 1
                while (sequenceNumber > expected) {
                    logWarn("Sequence gap for run $runId: expected $expected, got $sequenceNumber")
                    val missingEvents = fetchMissingEvents(runId, expected, sequenceNumber - 1)
                    missingEvents.forEach { sendEvent(session, it) }
                    expected = session.lastSentSequenceNumber + 1
                }
                sendEventFromController(session, event)
            }
        }
    }

    @MessageHandler
    fun onStreamEventsRequest(message: Message<StreamFlowRunRequest>) {
        val request = message.body()
        val streamAddress = message.headers()[BusHeader.STREAM_REPLY_ADDRESS]
        val runId = request.runId

        logInfo("Received request to stream run $runId → $streamAddress")

        // Load flow_runs record once to get metadata
        val flowRun = flowRunsDao.findByFlowRunId(runId)
        if (flowRun == null) {
            logError("Flow run not found: $runId")
            return
        }

        val flowName = flowRun.flowName ?: ""
        val flowId = flowRun.flowId ?: ""

        val storedEvents = flowRunEventsDao.findByRunIdWithEvents(runId)
        logInfo("Found ${storedEvents.size} events for run $runId")

        val session = SessionState(streamAddress, 0, flowName, flowId, runId)
        storedEvents.forEach { record -> sendEvent(session, record) }

        openSessions.computeIfAbsent(runId) { mutableListOf() }.add(session)

        val lastSentSequenceNumber = session.lastSentSequenceNumber
        logInfo(
            "Streamed ${storedEvents.size} events  $runId -> $streamAddress, last sequence: $lastSentSequenceNumber"
        )
    }

    @MessageHandler
    fun onUnsubscribeStream(message: Message<UnsubscribeStream>) {
        val request = message.body()
        val unsubscribeStreamAddress = request.streamAddress
        logInfo("Unsubscribing from stream address : $unsubscribeStreamAddress")
        val sessionState =
            openSessions.filter { it.value.any { it.streamAddress == unsubscribeStreamAddress } }
        if (sessionState.isEmpty()) {
            return logInfo("Session not found for $unsubscribeStreamAddress")
        }
        sessionState.forEach {
            val runId = it.key
            logInfo(
                "Cleaning up session state for stream address $unsubscribeStreamAddress and run id $runId"
            )
            val sessions = openSessions[runId]
            val removed =
                sessions?.removeIf { s -> s.streamAddress == unsubscribeStreamAddress } ?: false
            if (!removed) {
                return logWarn(
                    "Could not find session state to remove for $unsubscribeStreamAddress"
                )
            }
            if (sessions.isEmpty()) {
                logInfo("No session states for runid $runId, cleaning up")
                openSessions.remove(runId)
            }
        }
    }

    private fun fetchMissingEvents(runId: String, from: Int, to: Int): List<FlowRunEventsRecord> {
        logInfo("Fetching missing events for run $runId: $from..$to")
        return flowRunEventsDao
            .findByRunIdAfterSequence(runId, from - 1)
            .filter { it.sequenceNumber!! in from..to }
            .sortedBy { it.sequenceNumber }
            .also { logInfo("Fetched ${it.size} missing events for run $runId") }
    }

    private fun sendEvent(session: SessionState, record: FlowRunEventsRecord): Int {
        val seq = record.sequenceNumber!!
        if (seq <= session.lastSentSequenceNumber) {
            logWarn(
                "Skipping duplicate/out-of-order event seq=$seq (last sent=${session.lastSentSequenceNumber})"
            )
            return session.lastSentSequenceNumber
        }
        val controllerEvent = reconstructControllerEvent(record, session)
        val flowEvent = asFlowRunEvent(controllerEvent)
        send(session.streamAddress, flowEvent)
        session.lastSentSequenceNumber = seq
        return seq
    }

    private fun sendEventFromController(
        session: SessionState,
        controllerEvent: ControllerEvent,
    ): Int {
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

    private fun reconstructControllerEvent(
        record: FlowRunEventsRecord,
        session: SessionState,
    ): ControllerEvent = controllerEvent {
        this.flowName = session.flowName
        this.flowId = session.flowId
        this.runId = session.runId
        this.sequenceNumber = record.sequenceNumber!!
        this.timestamp = record.createdAt!!.asProtoTimestamp()

        when (record.eventType) {
            EventType.lifecycle -> {
                this.lifecycleEvent = LifecycleEvent.parseFrom(record.eventData)
            }
            EventType.flow -> {
                this.flowEvent = ProtoBytes.parseFrom(record.eventData)
            }
            null -> {
                // Should not happen with non-nullable constraint
            }
        }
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

data class SessionState(
    val streamAddress: String,
    var lastSentSequenceNumber: Int = 0,
    val flowName: String,
    val flowId: String,
    val runId: String,
)
