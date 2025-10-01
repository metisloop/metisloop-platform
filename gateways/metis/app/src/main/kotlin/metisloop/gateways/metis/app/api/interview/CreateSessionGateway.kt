package metisloop.gateways.metis.app.api.interview

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.interview.CreateSessionRequest
import metisloop.gateways.metis.api.interview.createSessionResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.shared.lib.ext.getUserId
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class CreateSessionGateway(context: MetisContext) : BaseVerticle() {

    private val interviewClient = context.interviewServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.InterviewAddress.CREATE_SESSION_ADDRESS)
    }

    @MessageHandler
    fun onCreateSessionRequest(message: Message<CreateSessionRequest>) {
        val request = message.body()
        logInfo("Received request to create interview session: $request")

        val userId = message.headers().getUserId() ?: throw NotFoundException("User ID not found")

        val response =
            interviewClient.createSession(
                message.headers(),
                metisloop.services.interview.api.createSessionRequest {
                    this.orgId = request.orgId
                    this.moderatorId = userId
                },
            )

        message.reply(
            createSessionResponse {
                this.status = response.status
                if (response.hasSession()) {
                    this.session = asGatewayInterviewSession(response.session)
                }
            }
        )
    }
}
