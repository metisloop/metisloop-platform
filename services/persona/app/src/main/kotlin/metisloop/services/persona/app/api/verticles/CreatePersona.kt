package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.CreatePersonaRequest
import metisloop.services.persona.api.Trait
import metisloop.services.persona.api.createPersonaResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.api.PersonaMapper.fromProto
import metisloop.services.persona.app.api.PersonaMapper.toProtoPersona
import metisloop.services.persona.db.PersonaDaoFactory
import metisloop.services.persona.db.enums.Trait as DbTrait
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class CreatePersona(daoFactory: PersonaDaoFactory) : BaseVerticle() {

    private val personaDao = daoFactory.createPersonaDao()
    private val traitDao = daoFactory.createTraitDao()
    private val transactionManager = daoFactory.createTransactionManager()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(PersonaConst.VerticleAddress.CREATE_PERSONA_ADDRESS)
    }

    @MessageHandler
    fun onCreatePersonaRequest(message: Message<CreatePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to create persona: $request")

        validateRequest(request)

        val traits = asDbTrait(request.traitsList)

        val personaId = createUUID()
        transactionManager.withDaos(personaDao, traitDao) {
            personaDao.insert(
                orgId = request.orgId,
                name = request.name,
                role = request.role,
                personaId = personaId,
            )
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
            return message.reply(createPersonaResponse { this.status = internalErrorStatus() })
        }
    }

    private fun validateRequest(request: CreatePersonaRequest) {
        val error =
            when {
                request.orgId.isBlank() -> "Org ID cannot be empty"
                request.name.isBlank() -> "Name cannot be empty"
                request.role.isBlank() -> "Role cannot be empty"
                asDbTrait(request.traitsList).isEmpty() ->
                    "At least one valid trait must be specified"

                else -> null
            }
        if (error != null) throw ValidationException(error)
    }

    fun asDbTrait(protoTraits: List<Trait>): List<DbTrait> {
        return protoTraits.mapNotNull { fromProto(it) }
    }
}
