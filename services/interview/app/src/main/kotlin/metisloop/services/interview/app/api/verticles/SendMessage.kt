package metisloop.services.interview.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlinx.coroutines.runBlocking
import metisloop.services.flow.api.poller.FlowInputPoller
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

        // Poll for the latest lifecycle event to check if flow is ready for input
        runBlocking {
            val poller = FlowInputPoller(flowService)
            val result = poller.pollForInputReadiness(flowRunId)

            val inputId =
                when (result) {
                    is FlowInputPoller.InputReadyResult.Ready -> result.inputId
                    is FlowInputPoller.InputReadyResult.NotReady ->
                        throw ValidationException(
                            "Session is not ready to accept messages: ${result.reason}"
                        )
                }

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
