package metisloop.services.persona.app.api

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.GetPersonaRequest
import metisloop.services.persona.api.ListPersonasRequest
import metisloop.services.persona.api.getPersonaResponse
import metisloop.services.persona.api.listPersonasResponse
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
class PersonaReadVerticle(daoFactory: PersonaDaoFactory) : BaseVerticle() {

    private val personaDao = daoFactory.createPersonaDao()

    override fun resolveAddress(config: JsonObject): String {
        return PersonaConst.VerticleAddress.READ_PERSONA_ADDRESS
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

        val personaId = request.id.toIntOrNull()
        if (personaId == null) {
            logError("Invalid persona ID format: ${request.id}")
            return message.reply(
                getPersonaResponse {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        val personaRecord = personaDao.findByPersonaId(personaId)
        if (personaRecord == null) {
            logError("Persona not found with ID: $personaId")
            return message.reply(
                getPersonaResponse { this.status = failStatus(StatusErrors.NOT_FOUND_STATUS_ERROR) }
            )
        }

        val traits = personaDao.findTraits(personaId)
        val persona = persona {
            this.id = personaRecord.personaId?.toString() ?: ""
            this.name = personaRecord.name ?: ""
            this.role = personaRecord.role ?: ""
            this.traits.addAll(TraitMapper.toProtoList(traits))
            personaRecord.createdAt?.let { timestamp ->
                this.createdAt = timestamp.asProtoTimestamp()
            }
            personaRecord.updatedAt?.let { timestamp ->
                this.updatedAt = timestamp.asProtoTimestamp()
            }
        }

        message.reply(
            getPersonaResponse {
                this.status = successStatus()
                this.persona = persona
            }
        )
    }

    @MessageHandler
    suspend fun onListPersonasRequest(message: Message<ListPersonasRequest>) {
        val request = message.body()
        logInfo("Received request to list personas: $request")

        val personaRecords = personaDao.findAll()
        val personas =
            personaRecords.map { record ->
                val traits = personaDao.findTraits(record.personaId ?: 0)
                persona {
                    this.id = record.personaId?.toString() ?: ""
                    this.name = record.name ?: ""
                    this.role = record.role ?: ""
                    this.traits.addAll(TraitMapper.toProtoList(traits))
                    record.createdAt?.let { timestamp ->
                        this.createdAt = timestamp.asProtoTimestamp()
                    }
                    record.updatedAt?.let { timestamp ->
                        this.updatedAt = timestamp.asProtoTimestamp()
                    }
                }
            }

        message.reply(
            listPersonasResponse {
                this.status = successStatus()
                this.personas.addAll(personas)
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
