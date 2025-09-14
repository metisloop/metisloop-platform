package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.CreatePersonaRequest
import metisloop.services.persona.api.Trait
import metisloop.services.persona.api.createPersonaResponse
import metisloop.services.persona.api.persona
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.api.PersonaMapper.fromProto
import metisloop.services.persona.app.api.PersonaMapper.toProtoPersona
import metisloop.services.persona.db.PersonaDaoFactory
import metisloop.services.persona.db.enums.Trait as DbTrait
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.ext.successStatus
import metisloop.shared.proto.status.StatusErrors

@Suppress("unused")
class CreatePersona(daoFactory: PersonaDaoFactory) : BaseVerticle() {

    private val personaDao = daoFactory.createPersonaDao()
    private val traitDao = daoFactory.createTraitDao()
    private val transactionManager = daoFactory.createTransactionManager()

    override fun resolveAddress(config: JsonObject): String {
        return PersonaConst.VerticleAddress.CREATE_PERSONA_ADDRESS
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

        val traits = asDbTrait(request.traitsList)

        val personaId = createUUID()
        transactionManager.withDaos(personaDao, traitDao) {
            personaDao.insert(name = request.name, role = request.role, personaId = personaId)
            traitDao.addTraits(personaId, traits)
        }

        notifySlack("Created new persona '${request.name}'", ":robot_face:")

        val createdPersona = personaDao.findByPersonaId(personaId)
        if (createdPersona != null) {
            val personaTraits = traitDao.findByPersonaId(personaId)
            val response = createPersonaResponse {
                this.status = successStatus()
                this.persona = toProtoPersona(createdPersona, personaTraits)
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

    private fun validateCreatePersonaRequest(request: CreatePersonaRequest): String? {
        if (request.name.isBlank()) {
            return "Name cannot be empty"
        }
        if (request.role.isBlank()) {
            return "Role cannot be empty"
        }
        val traits = asDbTrait(request.traitsList)
        if (traits.isEmpty()) {
            return "At least one valid trait must be specified"
        }
        return null
    }

    fun asDbTrait(protoTraits: List<Trait>): List<DbTrait> {
        return protoTraits.mapNotNull { fromProto(it) }
    }
}
