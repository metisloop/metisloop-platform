package metisloop.services.interview.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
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

        val messageText = request.message

        // Store message in database
        messageDao.insert(
            sessionId = request.sessionId,
            senderType = "user",
            senderId = request.userId,
            message = messageText,
            sentAt = java.time.OffsetDateTime.now(),
        )

        logInfo("Sent message from user ${request.userId} to session ${request.sessionId}")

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
