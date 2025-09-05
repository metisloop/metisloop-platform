package metisloop.gateways.metis.app.api.persona

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.MetisConst
import metisloop.gateways.metis.api.GetPersonaRequest
import metisloop.gateways.metis.api.getPersonaResponse
import metisloop.services.persona.api.PersonaServiceClient
import metisloop.shared.api.ext.successStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class PersonaReadGateway(private val personaClient: PersonaServiceClient) : BaseVerticle() {

    override fun resolveAddress(config: JsonObject): String {
        return MetisConst.VerticleAddress.READ_PERSONA_ADDRESS
    }

    @MessageHandler
    suspend fun onGetPersonaRequest(message: Message<GetPersonaRequest>) {
        val request = message.body()
        logInfo("Received request to get persona: $request")

        message.reply(
            getPersonaResponse {
                this.status = successStatus()
                this.persona = persona
            }
        )
    }
}
