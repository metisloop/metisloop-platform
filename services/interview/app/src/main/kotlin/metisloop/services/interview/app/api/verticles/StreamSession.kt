package metisloop.services.interview.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.interview.api.SessionEventKt
import metisloop.services.interview.api.StreamSessionRequest
import metisloop.services.interview.api.personaContext
import metisloop.services.interview.api.sessionEvent
import metisloop.services.interview.app.InterviewConst
import metisloop.services.interview.app.InterviewContext
import metisloop.services.interview.db.tables.records.InterviewSessionsRecord
import metisloop.shared.lib.UnsubscribeStream
import metisloop.shared.lib.ext.getStreamReplyAddress
import metisloop.shared.lib.ext.toOffsetDateTime
import metisloop.shared.lib.ext.unpack
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.patterns.CancellableObserver
import metisloop.shared.lib.patterns.observe
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEvent
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEvent.EventCase

@Suppress("unused")
class StreamSession(private val context: InterviewContext) : BaseVerticle() {

    private val sessionDao = context.daoFactory.createInterviewSessionDao()
    private val messageDao = context.daoFactory.createInterviewMessageDao()

    private val observers = mutableMapOf<String, CancellableObserver<Any, FlowRunEvent>>()

    private val flowService = context.flowServiceClient.service()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(InterviewConst.VerticleAddress.STREAM_SESSION_ADDRESS)
    }

    @MessageHandler
    fun onStreamSessionRequest(message: Message<StreamSessionRequest>) {
        val request = message.body()

        val streamAddress =
            message.headers().getStreamReplyAddress()
                ?: throw NotFoundException("Stream reply address not found in message headers")

        logInfo("Received request to stream session: $request with reply address $streamAddress")

        val session =
            sessionDao.findBySessionId(request.sessionId)
                ?: throw NotFoundException("Interview session not found")

        val observer =
            observe<FlowRunEvent>(
                onNext = { flowRunEvent ->
                    if (flowRunEvent.hasFlowEvent()) {
                        val flowEvent =
                            flowRunEvent.flowEvent.unpack(InterviewSessionEvent.parser())
                        handleFlowEvent(streamAddress, session, flowRunEvent.metadata, flowEvent)
                    }
                },
                onError = { error ->
                    logError(
                        "Stream error in interview flow: ${error.message}",
                        error as? Exception,
                    )
                },
                onComplete = { logInfo("Interview flow stream completed") },
            )

        flowService.streamFlow(session.flowRunId!!, observer)

        observers[streamAddress] = observer
    }

    @MessageHandler
    fun onUnsubscribeStream(message: Message<UnsubscribeStream>) {
        val request = message.body()
        val streamAddress = request.streamAddress
        logInfo("Received unsubscribe for stream address :$streamAddress")
        val observer =
            observers.remove(streamAddress)
                ?: return logWarn("No observers found for stream address $streamAddress")
        logInfo("Cancelling observer for stream address : $streamAddress")
        observer.cancel()
    }

    private fun handleFlowEvent(
        streamAddress: String,
        session: InterviewSessionsRecord,
        metadata: FlowRunEvent.Metadata,
        flowEvent: InterviewSessionEvent,
    ) {
        val event =
            when (flowEvent.eventCase) {
                EventCase.SESSION_STARTED -> {
                    asSessionEvent(session, flowEvent.sessionStarted, metadata)
                }

                EventCase.PERSONA_ADDED -> {
                    asSessionEvent(flowEvent.personaAdded, metadata)
                }

                EventCase.PERSONA_REMOVED -> {
                    asSessionEvent(flowEvent.personaRemoved, metadata)
                }

                EventCase.USER_MESSAGE_RECEIVED -> {
                    asSessionEvent(flowEvent.userMessageReceived, metadata)
                }

                EventCase.PERSONA_RESPONSE_GENERATED -> {
                    // Store persona message in database
                    messageDao.insert(
                        sessionId = session.sessionId!!,
                        senderType = "persona",
                        senderId = flowEvent.personaResponseGenerated.personaId,
                        message = flowEvent.personaResponseGenerated.message,
                        sentAt = flowEvent.personaResponseGenerated.generatedAt.toOffsetDateTime(),
                    )
                    asSessionEvent(flowEvent.personaResponseGenerated, metadata)
                }

                EventCase.SESSION_ENDED -> {
                    asSessionEvent(session, flowEvent.sessionEnded, metadata)
                }

                else -> {
                    logInfo("Unexpected event received : $flowEvent")
                    null
                }
            }
        event?.let { send(streamAddress, it) }
    }

    private fun asSessionEvent(
        session: InterviewSessionsRecord,
        event: InterviewSessionEvent.SessionStarted,
        metadata: FlowRunEvent.Metadata,
    ) = sessionEvent {
        interviewerAdded =
            SessionEventKt.interviewerAdded {
                userId = event.moderatorId
                role = metisloop.services.interview.api.InterviewerRole.INTERVIEWER_ROLE_MODERATOR
            }
    }

    private fun asSessionEvent(
        event: InterviewSessionEvent.PersonaAdded,
        metadata: FlowRunEvent.Metadata,
    ) = sessionEvent {
        personaAdded =
            SessionEventKt.personaAdded {
                personaId = event.personaId
                context = personaContext { scenarioRunIds.addAll(event.scenarioRunIdsList) }
            }
    }

    private fun asSessionEvent(
        event: InterviewSessionEvent.PersonaRemoved,
        metadata: FlowRunEvent.Metadata,
    ) = sessionEvent {
        personaRemoved = SessionEventKt.personaRemoved { personaId = event.personaId }
    }

    private fun asSessionEvent(
        event: InterviewSessionEvent.UserMessageReceived,
        metadata: FlowRunEvent.Metadata,
    ) = sessionEvent {
        interviewerMessage =
            SessionEventKt.interviewerMessage {
                userId = event.userId
                message = event.message
                sentAt = event.receivedAt
            }
    }

    private fun asSessionEvent(
        event: InterviewSessionEvent.PersonaResponseGenerated,
        metadata: FlowRunEvent.Metadata,
    ) = sessionEvent {
        personaMessage =
            SessionEventKt.personaMessage {
                personaId = event.personaId
                message = event.message
                sentAt = event.generatedAt
            }
    }

    private fun asSessionEvent(
        session: InterviewSessionsRecord,
        event: InterviewSessionEvent.SessionEnded,
        metadata: FlowRunEvent.Metadata,
    ) = sessionEvent {
        sessionEnded =
            SessionEventKt.sessionEnded {
                sessionId = session.sessionId!!
                endedAt = event.endedAt
            }
    }
}
