package metisloop.gateways.metis.app.api.persona

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.persona.UpdatePersonaRequest
import metisloop.gateways.metis.api.persona.updatePersonaResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.persona.api.updatePersonaRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class UpdatePersonaGateway(context: MetisContext) : BaseVerticle() {

    private val personaClient = context.personaServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.PersonaAddress.UPDATE_PERSONA_ADDRESS)
    }

    @MessageHandler
    fun onUpdatePersonaRequest(message: Message<UpdatePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to update persona: $request")

        val serviceRequest = updatePersonaRequest {
            this.id = request.id
            if (request.hasUpdates()) {
                this.updates =
                    metisloop.services.persona.api.UpdatePersonaRequest.PersonaUpdates.newBuilder()
                        .apply {
                            if (request.updates.hasName()) {
                                this.name = request.updates.name
                            }
                            if (request.updates.hasStatus()) {
                                this.status = asServicePersonaStatus(request.updates.status)
                            }
                        }
                        .build()
            }
        }

        val response = personaClient.updatePersona(message.headers(), serviceRequest)

        message.reply(updatePersonaResponse { this.status = response.status })
    }
}
