package metisloop.gateways.metis.app.api.interview

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.interview.GetSessionRequest
import metisloop.gateways.metis.api.interview.getSessionResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GetSessionGateway(context: MetisContext) : BaseVerticle() {

    private val interviewClient = context.interviewServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.InterviewAddress.GET_SESSION_ADDRESS)
    }

    @MessageHandler
    fun onGetSessionRequest(message: Message<GetSessionRequest>) {
        val request = message.body()
        logInfo("Received request to get interview session: $request")

        val response =
            interviewClient.getSession(
                message.headers(),
                metisloop.services.interview.api.getSessionRequest {
                    this.sessionId = request.sessionId
                },
            )

        message.reply(
            getSessionResponse {
                this.status = response.status
                if (response.hasSession()) {
                    this.session = asGatewayInterviewSession(response.session)
                }
            }
        )
    }
}
