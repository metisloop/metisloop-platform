package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.UpdatePersonaRequest
import metisloop.services.persona.api.updatePersonaResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.api.PersonaMapper
import metisloop.services.persona.db.PersonaDaoFactory
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class UpdatePersona(daoFactory: PersonaDaoFactory) : BaseVerticle() {

    private val personaDao = daoFactory.createPersonaDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(PersonaConst.VerticleAddress.UPDATE_PERSONA_ADDRESS)
    }

    @MessageHandler
    fun onUpdatePersonaRequest(message: Message<UpdatePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to update persona: $request")

        val validationError = validateUpdatePersonaRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        val personaId = request.id
        val updates = request.updates

        val existingPersona =
            personaDao.findByPersonaId(personaId)
                ?: throw NotFoundException("Persona not found with ID: $personaId")

        val newName = if (updates.hasName()) updates.name else null
        val newStatus =
            if (updates.hasStatus()) PersonaMapper.fromProtoStatus(updates.status) else null

        personaDao.updateByPersonaId(personaId = personaId, name = newName, status = newStatus)

        logInfo("Successfully updated persona with ID: $personaId")

        val statusChange = if (newStatus != null) " (status: ${updates.status})" else ""
        val nameChange = if (newName != null) " (name: '$newName')" else ""
        notifySlack(
            "Updated persona '${existingPersona.name}'$nameChange$statusChange",
            ":pencil2:",
        )

        message.reply(updatePersonaResponse { this.status = successStatus() })
    }

    private fun validateUpdatePersonaRequest(request: UpdatePersonaRequest): String? {
        if (request.id.isBlank()) {
            return "ID cannot be empty"
        }
        if (!request.hasUpdates()) {
            return "Updates cannot be empty"
        }
        val updates = request.updates
        if (!updates.hasName() && !updates.hasStatus()) {
            return "At least one field must be specified for update"
        }
        if (updates.hasName() && updates.name.isBlank()) {
            return "Name cannot be blank"
        }
        return null
    }
}
