package metisloop.gateways.metis.app.api.interview

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.interview.SendMessageRequest
import metisloop.gateways.metis.api.interview.sendMessageResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class SendMessageGateway(context: MetisContext) : BaseVerticle() {

    private val interviewClient = context.interviewServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.InterviewAddress.SEND_MESSAGE_ADDRESS)
    }

    @MessageHandler
    fun onSendMessageRequest(message: Message<SendMessageRequest>) {
        val request = message.body()
        logInfo("Received request to send message: $request")

        val response =
            interviewClient.sendMessage(
                message.headers(),
                metisloop.services.interview.api.sendMessageRequest {
                    this.sessionId = request.sessionId
                    this.userId = message.headers().get(SharedConst.BusHeader.USER_ID)
                    this.message = request.message
                },
            )

        message.reply(
            sendMessageResponse {
                this.status = response.status
                if (response.hasSession()) {
                    this.session = asGatewayInterviewSession(response.session)
                }
            }
        )
    }
}
