package metisloop.gateways.metis.app.api.persona

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.DeletePersonaRequest
import metisloop.gateways.metis.api.deletePersonaResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.persona.api.deletePersonaRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class DeletePersonaGateway(context: MetisContext) : BaseVerticle() {

    private val personaClient = context.personaServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.PersonaAddress.DELETE_PERSONA_ADDRESS)
    }

    @MessageHandler
    fun onDeletePersonaRequest(message: Message<DeletePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to delete persona: $request")

        val response =
            personaClient.deletePersona(
                message.headers(),
                deletePersonaRequest { this.id = request.id },
            )

        message.reply(deletePersonaResponse { this.status = response.status })
    }
}
