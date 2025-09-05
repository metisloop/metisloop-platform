package metisloop.gateways.metis.app.api.persona

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.MetisConst
import metisloop.gateways.metis.api.CreatePersonaRequest
import metisloop.gateways.metis.api.createPersonaResponse
import metisloop.services.persona.api.PersonaServiceClient
import metisloop.shared.api.ext.successStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class PersonaWriteVerticle(personaClient: PersonaServiceClient) : BaseVerticle() {

    override fun resolveAddress(config: JsonObject): String {
        return MetisConst.VerticleAddress.WRITE_PERSONA_ADDRESS
    }

    @MessageHandler
    suspend fun onCreatePersonaRequest(message: Message<CreatePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to get persona: $request")

        message.reply(
            createPersonaResponse {
                this.status = successStatus()
                this.persona = persona
            }
        )
    }
}
