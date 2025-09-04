package metisloop.services.persona.app.api

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.CreatePersonaRequest
import metisloop.services.persona.api.DeletePersonaRequest
import metisloop.services.persona.api.createPersonaResponse
import metisloop.services.persona.api.deletePersonaResponse
import metisloop.services.persona.api.persona
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.db.PersonaDaoFactory
import metisloop.shared.api.ext.failStatus
import metisloop.shared.api.ext.successStatus
import metisloop.shared.api.status.StatusErrors
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class PersonaWriteVerticle(daoFactory: PersonaDaoFactory) : BaseVerticle() {

    private val personaDao = daoFactory.createPersonaDao()

    override fun resolveAddress(config: JsonObject): String {
        return PersonaConst.VerticleAddress.WRITE_PERSONA_ADDRESS
    }

    @MessageHandler
    fun onDeletePersonaRequest(message: Message<DeletePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to delete persona: $request")

        val validationError = validateDeletePersonaRequest(request)
        if (validationError != null) {
            logError("Validation failed: $validationError")
            return message.reply(
                deletePersonaResponse {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        val personaId = request.id.toIntOrNull()
        if (personaId == null) {
            logError("Invalid persona ID format: ${request.id}")
            return message.reply(
                deletePersonaResponse {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        val existingPersona = personaDao.findByPersonaId(personaId)
        if (existingPersona == null) {
            logError("Persona not found with ID: $personaId")
            return message.reply(
                deletePersonaResponse {
                    this.status = failStatus(StatusErrors.NOT_FOUND_STATUS_ERROR)
                }
            )
        }

        personaDao.deleteByPersonaId(personaId)
        logInfo("Successfully deleted persona with ID: $personaId")

        message.reply(deletePersonaResponse { this.status = successStatus() })
    }

    @MessageHandler
    fun onCreatePersonaRequest(message: Message<CreatePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to create persona: $request")

        val validationError = validateCreatePersonaRequest(request)
        if (validationError != null) {
            logError("Validation failed: $validationError")
            return message.reply(
                createPersonaResponse {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        val traits = TraitMapper.fromProtoList(request.traitsList)

        val personaId = personaDao.insert(name = request.name, role = request.role, traits = traits)

        val createdPersona = personaDao.findByPersonaId(personaId)
        if (createdPersona != null) {
            val personaTraits = personaDao.findTraits(personaId)
            val response = createPersonaResponse {
                this.status = successStatus()
                this.persona = persona {
                    this.id = personaId.toString()
                    this.name = createdPersona.name ?: ""
                    this.role = createdPersona.role ?: ""
                    this.traits.addAll(TraitMapper.toProtoList(personaTraits))
                    createdPersona.createdAt?.let { timestamp ->
                        this.createdAt = timestamp.asProtoTimestamp()
                    }
                    createdPersona.updatedAt?.let { timestamp ->
                        this.updatedAt = timestamp.asProtoTimestamp()
                    }
                }
            }
            message.reply(response)
        } else {
            logError("Failed to retrieve created persona with ID: $personaId")
            return message.reply(
                createPersonaResponse {
                    this.status = failStatus(StatusErrors.INTERNAL_ERROR_STATUS_ERROR)
                }
            )
        }
    }

    private fun validateDeletePersonaRequest(request: DeletePersonaRequest): String? {
        if (request.id.isBlank()) {
            return "ID cannot be empty"
        }
        return null
    }

    private fun validateCreatePersonaRequest(request: CreatePersonaRequest): String? {
        if (request.name.isBlank()) {
            return "Name cannot be empty"
        }
        if (request.role.isBlank()) {
            return "Role cannot be empty"
        }
        val traits = TraitMapper.fromProtoList(request.traitsList)
        if (traits.isEmpty()) {
            return "At least one valid trait must be specified"
        }
        return null
    }
}
