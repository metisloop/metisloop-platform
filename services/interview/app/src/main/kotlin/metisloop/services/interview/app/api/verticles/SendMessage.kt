package metisloop.services.interview.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import metisloop.services.flow.api.observer.FlowEventsObserver
import metisloop.services.interview.api.SendMessageRequest
import metisloop.services.interview.api.interviewSession
import metisloop.services.interview.api.sendMessageResponse
import metisloop.services.interview.app.InterviewConst
import metisloop.services.interview.app.InterviewContext
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEvent
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInputKt.sendMessageInput
import metisloop.workflows.flows.interviewsession.v1.interviewSessionInput

@Suppress("unused")
class SendMessage(context: InterviewContext) : BaseVerticle() {

    private val sessionDao = context.daoFactory.createInterviewSessionDao()
    private val messageDao = context.daoFactory.createInterviewMessageDao()
    private val flowService = context.flowServiceClient.service()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(InterviewConst.VerticleAddress.SEND_MESSAGE_ADDRESS)
    }

    @MessageHandler
    fun onSendMessageRequest(message: Message<SendMessageRequest>) {
        val request = message.body()
        logInfo("Received request to send message: $request")

        val validationError = validateSendMessageRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        val session =
            sessionDao.findBySessionId(request.sessionId)
                ?: throw NotFoundException("Interview session not found")

        // Check if session has an active flow run
        val flowRunId =
            session.flowRunId ?: throw ValidationException("Interview session has no active flow")

        val messageText = request.message

        // Stream flow to check if we can accept input
        runBlocking {
            val flowObserver = FlowEventsObserver(InterviewSessionEvent.parser())
            flowService.streamFlow(flowRunId, flowObserver.observe())

            // Poll through all existing lifecycle events to find the last one
            val lifecycleEvents = mutableListOf<metisloop.workflow.domain.LifecycleEvent>()
            var keepPolling = true

            try {
                while (keepPolling) {
                    val lifecycleEvent = flowObserver.pollLifecycleUntil(1.seconds) { true }
                    lifecycleEvents.add(lifecycleEvent)
                }
            } catch (e: IllegalStateException) {
                // No more lifecycle events - this is expected
                logInfo("Finished polling lifecycle events, found ${lifecycleEvents.size} events")
            }

            // Check if the last lifecycle event is hasNodeInputRequested
            val lastLifecycleEvent = lifecycleEvents.lastOrNull()

            if (lastLifecycleEvent == null || !lastLifecycleEvent.hasNodeInputRequested()) {
                flowObserver.close()
                throw ValidationException("Session is not ready to accept messages")
            }

            // Get the input ID and submit the message
            val inputId = lastLifecycleEvent.nodeInputRequested.inputId

            // Store message in database
            messageDao.insert(
                sessionId = request.sessionId,
                senderType = "user",
                senderId = request.userId,
                message = messageText,
                sentAt = java.time.OffsetDateTime.now(),
            )

            // Submit the message input to the flow
            flowService.submitInput(
                flowRunId,
                inputId,
                interviewSessionInput {
                    this.sendMessage = sendMessageInput {
                        this.userId = request.userId
                        this.message = messageText
                    }
                },
            )

            flowObserver.close()

            logInfo("Sent message from user ${request.userId} to session ${request.sessionId}")
        }

        message.reply(
            sendMessageResponse {
                this.status = successStatus()
                this.session = interviewSession {
                    this.id = session.sessionId!!
                    this.orgId = session.orgId!!
                }
            }
        )
    }

    private fun validateSendMessageRequest(request: SendMessageRequest): String? {
        if (request.sessionId.isBlank()) {
            return "Session ID cannot be empty"
        }
        if (request.userId.isBlank()) {
            return "User ID cannot be empty"
        }
        if (request.message.isBlank()) {
            return "Message cannot be empty"
        }
        return null
    }
}
