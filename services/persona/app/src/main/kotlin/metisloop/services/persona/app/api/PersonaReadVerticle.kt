package metisloop.services.persona.app.api

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.ListPersonasRequest
import metisloop.services.persona.api.listPersonasResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.db.PersonaDaoFactory
import metisloop.shared.api.ext.successStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class PersonaReadVerticle(daoFactory: PersonaDaoFactory) : BaseVerticle() {

    private val personaDao = daoFactory.createPersonaDao()

    override fun resolveAddress(config: JsonObject): String {
        return PersonaConst.VerticleAddress.READ_PERSONA_ADDRESS
    }

    @MessageHandler
    suspend fun onListPersonasRequest(message: Message<ListPersonasRequest>) {
        val request = message.body()
        logInfo("Received request to create flow: $request")
        message.reply(listPersonasResponse { this.status = successStatus() })
    }
}
