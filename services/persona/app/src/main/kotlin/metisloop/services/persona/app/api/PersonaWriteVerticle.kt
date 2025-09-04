package metisloop.services.persona.app.api

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.CreatePersonaRequest
import metisloop.services.persona.api.createPersonaResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.shared.api.ext.successStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class PersonaWriteVerticle() : BaseVerticle() {

    override fun resolveAddress(config: JsonObject): String {
        return PersonaConst.VerticleAddress.WRITE_PERSONA_ADDRESS
    }

    @MessageHandler
    suspend fun onCreatePersonaRequest(message: Message<CreatePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to create flow: $request")
        message.reply(createPersonaResponse { this.status = successStatus() })
    }
}
