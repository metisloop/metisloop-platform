package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.DeletePersonaRequest
import metisloop.services.persona.api.deletePersonaResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.db.PersonaDaoFactory
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.successStatus

@Suppress("unused")
class DeletePersona(daoFactory: PersonaDaoFactory) : BaseVerticle() {

    private val personaDao = daoFactory.createPersonaDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(PersonaConst.VerticleAddress.DELETE_PERSONA_ADDRESS)
    }

    @MessageHandler
    fun onDeletePersonaRequest(message: Message<DeletePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to delete persona: $request")

        val validationError = validateDeletePersonaRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        val personaId = request.id

        val existingPersona =
            personaDao.findByPersonaId(personaId)
                ?: throw NotFoundException("Persona not found with ID: $personaId")

        personaDao.deleteByPersonaId(personaId)
        logInfo("Successfully deleted persona with ID: $personaId")

        notifySlack("Deleted persona '${existingPersona.name}'", ":robot_face:")

        message.reply(deletePersonaResponse { this.status = successStatus() })
    }

    private fun validateDeletePersonaRequest(request: DeletePersonaRequest): String? {
        if (request.id.isBlank()) {
            return "ID cannot be empty"
        }
        return null
    }
}
