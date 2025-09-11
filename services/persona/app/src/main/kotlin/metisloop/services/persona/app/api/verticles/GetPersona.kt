package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.GetPersonaRequest
import metisloop.services.persona.api.getPersonaResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.api.PersonaMapper
import metisloop.services.persona.db.PersonaDaoFactory
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.ext.successStatus
import metisloop.shared.proto.status.StatusErrors

@Suppress("unused")
class GetPersona(daoFactory: PersonaDaoFactory) : BaseVerticle() {

    private val personaDao = daoFactory.createPersonaDao()
    private val traitDao = daoFactory.createTraitDao()

    override fun resolveAddress(config: JsonObject): String {
        return PersonaConst.VerticleAddress.GET_PERSONA_ADDRESS
    }

    @MessageHandler
    suspend fun onGetPersonaRequest(message: Message<GetPersonaRequest>) {
        val request = message.body()
        logInfo("Received request to get persona: $request")

        val validationError = validateGetPersonaRequest(request)
        if (validationError != null) {
            logError("Validation failed: $validationError")
            return message.reply(
                getPersonaResponse {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        val personaId = request.id

        val personaRecord = personaDao.findByPersonaId(personaId)
        if (personaRecord == null) {
            logError("Persona not found with ID: $personaId")
            return message.reply(
                getPersonaResponse { this.status = failStatus(StatusErrors.NOT_FOUND_STATUS_ERROR) }
            )
        }

        val traits = traitDao.findByPersonaId(personaId)
        val persona = PersonaMapper.toProtoPersona(personaRecord, traits)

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
