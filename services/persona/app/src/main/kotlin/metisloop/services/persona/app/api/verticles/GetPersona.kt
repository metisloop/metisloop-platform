package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.GetPersonaRequest
import metisloop.services.persona.api.getPersonaResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.api.PersonaMapper.toProtoPersona
import metisloop.services.persona.db.PersonaDaoFactory
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.successStatus

@Suppress("unused")
class GetPersona(daoFactory: PersonaDaoFactory) : BaseVerticle() {

    private val personaDao = daoFactory.createPersonaDao()
    private val traitDao = daoFactory.createTraitDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(PersonaConst.VerticleAddress.GET_PERSONA_ADDRESS)
    }

    @MessageHandler
    suspend fun onGetPersonaRequest(message: Message<GetPersonaRequest>) {
        val request = message.body()
        logInfo("Received request to get persona: $request")

        val validationError = validateGetPersonaRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        val personaId = request.id

        val personaRecord =
            personaDao.findByPersonaId(personaId)
                ?: throw NotFoundException("Persona not found with ID: $personaId")

        val traits = traitDao.findByPersonaId(personaId)
        val persona = toProtoPersona(personaRecord, traits)

        message.reply(
            getPersonaResponse {
                this.status = successStatus()
                this.persona = persona
            }
        )
    }

    private fun validateGetPersonaRequest(request: GetPersonaRequest): String? {
        if (request.id.isBlank()) {
            return "ID cannot be empty"
        }
        return null
    }
}
