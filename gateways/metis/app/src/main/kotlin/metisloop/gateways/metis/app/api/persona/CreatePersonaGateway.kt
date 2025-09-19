package metisloop.gateways.metis.app.api.persona

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.CreatePersonaRequest
import metisloop.gateways.metis.api.createPersonaResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.persona.api.createPersonaRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class CreatePersonaGateway(context: MetisContext) : BaseVerticle() {

    private val personaClient = context.personaServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.PersonaAddress.CREATE_PERSONA_ADDRESS)
    }

    @MessageHandler
    fun onCreatePersonaRequest(message: Message<CreatePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to create persona: $request")

        val response =
            personaClient.createPersona(
                message.headers(),
                createPersonaRequest {
                    this.orgId = request.orgId
                    this.name = request.name
                    this.role = request.role
                    this.traits.addAll(request.traitsList.map { asServiceTrait(it) })
                },
            )

        message.reply(
            createPersonaResponse {
                this.status = response.status
                if (response.hasPersona()) {
                    this.persona = asGatewayPersona(response.persona)
                }
            }
        )
    }
}
