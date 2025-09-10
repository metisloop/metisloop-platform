package metisloop.gateways.metis.app.persona

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.MetisConst
import metisloop.gateways.metis.api.CreatePersonaRequest
import metisloop.gateways.metis.api.DeletePersonaRequest
import metisloop.gateways.metis.api.createPersonaResponse
import metisloop.gateways.metis.api.deletePersonaResponse
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.persona.api.createPersonaRequest
import metisloop.services.persona.api.deletePersonaRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class PersonaWriteGateway(context: MetisContext) : BaseVerticle() {

    private val personaClient = context.personaServiceClient

    override fun resolveAddress(config: JsonObject): String {
        return MetisConst.VerticleAddress.WRITE_PERSONA_ADDRESS
    }

    @MessageHandler
    fun onCreatePersonaRequest(message: Message<CreatePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to create persona: $request")

        val response =
            personaClient.createPersona(
                createPersonaRequest {
                    this.name = request.name
                    this.role = request.role
                    this.traits.addAll(request.traitsList.map { asServiceTrait(it) })
                }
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

    @MessageHandler
    fun onDeletePersonaRequest(message: Message<DeletePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to delete persona: $request")

        val response = personaClient.deletePersona(deletePersonaRequest { this.id = request.id })

        message.reply(deletePersonaResponse { this.status = response.status })
    }
}
