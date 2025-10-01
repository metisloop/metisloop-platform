package metisloop.gateways.metis.app.api.interview

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.SessionEventKt
import metisloop.gateways.metis.api.StreamSessionRequest
import metisloop.gateways.metis.api.personaContext
import metisloop.gateways.metis.api.sessionEvent
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.interview.api.SessionEvent
import metisloop.services.interview.api.streamSessionRequest
import metisloop.shared.lib.SharedConst.BusHeader
import metisloop.shared.lib.UnsubscribeStream
import metisloop.shared.lib.patterns.CancellableObserver
import metisloop.shared.lib.patterns.observe
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class StreamSessionGateway(context: MetisContext) : BaseVerticle() {

    private val interviewClient = context.interviewServiceClient
    private val observers = mutableMapOf<String, CancellableObserver<Any, SessionEvent>>()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.InterviewAddress.STREAM_SESSION_ADDRESS)
    }

    @MessageHandler
    fun onStreamSessionRequest(message: Message<StreamSessionRequest>) {
        val request = message.body()
        val streamAddress = message.headers()[BusHeader.STREAM_REPLY_ADDRESS]

        logInfo("Received request to stream session: $request with reply address $streamAddress")

        val serviceRequest = streamSessionRequest { sessionId = request.sessionId }

        val observer =
            observe<SessionEvent>(
                onNext = onNext@{ serviceEvent ->
                        val gatewayEvent =
                            when (serviceEvent.eventCase) {
                                SessionEvent.EventCase.SESSION_STARTED -> {
                                    asGatewayEvent(serviceEvent.sessionStarted)
                                }
                                SessionEvent.EventCase.INTERVIEWER_ADDED -> {
                                    asGatewayEvent(serviceEvent.interviewerAdded)
                                }
                                SessionEvent.EventCase.PERSONA_ADDED -> {
                                    asGatewayEvent(serviceEvent.personaAdded)
                                }
                                SessionEvent.EventCase.PERSONA_REMOVED -> {
                                    asGatewayEvent(serviceEvent.personaRemoved)
                                }
                                SessionEvent.EventCase.INTERVIEWER_MESSAGE -> {
                                    asGatewayEvent(serviceEvent.interviewerMessage)
                                }
                                SessionEvent.EventCase.PERSONA_MESSAGE -> {
                                    asGatewayEvent(serviceEvent.personaMessage)
                                }
                                SessionEvent.EventCase.SESSION_ENDED -> {
                                    asGatewayEvent(serviceEvent.sessionEnded)
                                }
                                SessionEvent.EventCase.EVENT_NOT_SET -> {
                                    logWarn("Received empty event, skipping")
                                    return@onNext
                                }
                            }
                        send(streamAddress, gatewayEvent)
                    },
                onError = { error ->
                    logError(
                        "Stream error in interview session: ${error.message}",
                        error as? Exception,
                    )
                },
                onComplete = { logInfo("Interview session stream completed") },
            )

        interviewClient.streamSession(message.headers(), serviceRequest, observer)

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

    private fun asGatewayEvent(event: SessionEvent.SessionStarted) = sessionEvent {
        this.interviewerAdded =
            SessionEventKt.interviewerAdded {
                userId = event.sessionId // Placeholder - should be actual moderator
                role = metisloop.gateways.metis.api.InterviewerRole.INTERVIEWER_ROLE_MODERATOR
            }
    }

    private fun asGatewayEvent(event: SessionEvent.InterviewerAdded) = sessionEvent {
        this.interviewerAdded =
            SessionEventKt.interviewerAdded {
                userId = event.userId
                role = metisloop.gateways.metis.api.InterviewerRole.forNumber(event.role.number)!!
            }
    }

    private fun asGatewayEvent(event: SessionEvent.PersonaAdded) = sessionEvent {
        this.personaAdded =
            SessionEventKt.personaAdded {
                personaId = event.personaId
                context = personaContext { scenarioRunIds.addAll(event.context.scenarioRunIdsList) }
            }
    }

    private fun asGatewayEvent(event: SessionEvent.PersonaRemoved) = sessionEvent {
        this.personaRemoved = SessionEventKt.personaRemoved { personaId = event.personaId }
    }

    private fun asGatewayEvent(event: SessionEvent.InterviewerMessage) = sessionEvent {
        this.interviewerMessage =
            SessionEventKt.interviewerMessage {
                userId = event.userId
                message = event.message
                sentAt = event.sentAt
            }
    }

    private fun asGatewayEvent(event: SessionEvent.PersonaMessage) = sessionEvent {
        this.personaMessage =
            SessionEventKt.personaMessage {
                personaId = event.personaId
                message = event.message
                sentAt = event.sentAt
            }
    }

    private fun asGatewayEvent(event: SessionEvent.SessionEnded) = sessionEvent {
        this.interviewerAdded =
            SessionEventKt.interviewerAdded {
                userId = event.sessionId // Placeholder
                role = metisloop.gateways.metis.api.InterviewerRole.INTERVIEWER_ROLE_MODERATOR
            }
    }
}
