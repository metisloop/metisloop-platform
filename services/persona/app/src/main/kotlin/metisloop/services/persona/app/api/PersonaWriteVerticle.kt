package metisloop.services.persona.app.api

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.PersonaConst
import metisloop.services.persona.api.CreatePersonaRequest
import metisloop.services.persona.api.DeletePersonaRequest
import metisloop.services.persona.api.createPersonaResponse
import metisloop.services.persona.api.deletePersonaResponse
import metisloop.services.persona.app.db.PersonaDaoFactory
import metisloop.shared.lib.db.createEntityId
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.ext.successStatus
import metisloop.shared.proto.status.StatusErrors

@Suppress("unused")
class PersonaWriteVerticle(daoFactory: PersonaDaoFactory) : BaseVerticle() {

    private val personaDao = daoFactory.createPersonaDao()
    private val traitDao = daoFactory.createTraitDao()
    private val transactionManager = daoFactory.createTransactionManager()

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

        val personaId = request.id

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

        val traits = PersonaMapper.fromProtoList(request.traitsList)

        val personaId = createEntityId()
        transactionManager.withDaos(personaDao, traitDao) {
            personaDao.insert(name = request.name, role = request.role, personaId = personaId)
            traitDao.addTraits(personaId, traits)
        }

        val createdPersona = personaDao.findByPersonaId(personaId)
        if (createdPersona != null) {
            val personaTraits = traitDao.findByPersonaId(personaId)
            val response = createPersonaResponse {
                this.status = successStatus()
                this.persona = PersonaMapper.toProtoPersona(createdPersona, personaTraits)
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
        val traits = PersonaMapper.fromProtoList(request.traitsList)
        if (traits.isEmpty()) {
            return "At least one valid trait must be specified"
        }
        return null
    }
}
