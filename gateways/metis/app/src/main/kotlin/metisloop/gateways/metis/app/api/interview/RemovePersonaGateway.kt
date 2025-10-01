package metisloop.gateways.metis.app.api.interview

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.interview.RemovePersonaRequest
import metisloop.gateways.metis.api.interview.removePersonaResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class RemovePersonaGateway(context: MetisContext) : BaseVerticle() {

    private val interviewClient = context.interviewServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.InterviewAddress.REMOVE_PERSONA_ADDRESS)
    }

    @MessageHandler
    fun onRemovePersonaRequest(message: Message<RemovePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to remove persona: $request")

        val response =
            interviewClient.removePersona(
                message.headers(),
                metisloop.services.interview.api.removePersonaRequest {
                    this.sessionId = request.sessionId
                    this.personaId = request.personaId
                },
            )

        message.reply(
            removePersonaResponse {
                this.status = response.status
                if (response.hasSession()) {
                    this.session = asGatewayInterviewSession(response.session)
                }
            }
        )
    }
}
