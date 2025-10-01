package metisloop.gateways.metis.app.api.interview

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.interview.AddPersonaRequest
import metisloop.gateways.metis.api.interview.addPersonaResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.interview.api.addPersonaRequest
import metisloop.services.interview.api.personaContext
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class AddPersonaGateway(context: MetisContext) : BaseVerticle() {

    private val interviewClient = context.interviewServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.InterviewAddress.ADD_PERSONA_ADDRESS)
    }

    @MessageHandler
    fun onAddPersonaRequest(message: Message<AddPersonaRequest>) {
        val request = message.body()
        logInfo("Received request to add persona: $request")

        val response =
            interviewClient.addPersona(
                message.headers(),
                addPersonaRequest {
                    this.sessionId = request.sessionId
                    this.personaId = request.personaId
                    this.context = personaContext {
                        this.scenarioRunIds.addAll(request.context.scenarioRunIdsList)
                    }
                },
            )

        message.reply(
            addPersonaResponse {
                this.status = response.status
                if (response.hasSession()) {
                    this.session = asGatewayInterviewSession(response.session)
                }
            }
        )
    }
}
