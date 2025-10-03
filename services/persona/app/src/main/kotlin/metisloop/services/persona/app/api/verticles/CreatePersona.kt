package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.Attribute
import metisloop.services.persona.api.CreatePersonaRequest
import metisloop.services.persona.api.createPersonaResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.api.PersonaMapper.fromProtoCreatedBy
import metisloop.services.persona.app.api.PersonaMapper.toProtoPersona
import metisloop.services.persona.db.PersonaAttributeDao
import metisloop.services.persona.db.PersonaDaoFactory
import metisloop.services.persona.db.PersonaWeightDao
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class CreatePersona(daoFactory: PersonaDaoFactory) : BaseVerticle() {

    private val personaDao = daoFactory.createPersonaDao()
    private val personaWeightDao = daoFactory.createPersonaWeightDao()
    private val personaAttributeDao = daoFactory.createPersonaAttributeDao()
    private val transactionManager = daoFactory.createTransactionManager()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(PersonaConst.VerticleAddress.CREATE_PERSONA_ADDRESS)
    }

    @MessageHandler
    fun onCreatePersonaRequest(message: Message<CreatePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to create persona: $request")

        validateRequest(request)

        val weights =
            request.weightsList.map {
                PersonaWeightDao.PersonaWeightData(it.name, it.description, it.weight)
            }
        val attributes =
            request.attributesList.map {
                PersonaAttributeDao.PersonaAttributeData(
                    it.attribute,
                    it.weight,
                    fromProtoCreatedBy(Attribute.CreateBy.CREATED_BY_SYSTEM),
                )
            }

        val personaId = createUUID()
        transactionManager.withDaos(personaDao, personaWeightDao, personaAttributeDao) {
            personaDao.insert(
                orgId = request.orgId,
                name = request.name,
                description = request.description,
                personaId = personaId,
                generatedSummary = request.generatedSummary,
                extendedSummary = request.extendedSummary.takeIf { it.isNotBlank() },
            )
            if (weights.isNotEmpty()) {
                personaWeightDao.insertBatch(personaId, weights)
            }
            if (attributes.isNotEmpty()) {
                personaAttributeDao.insertBatch(personaId, attributes)
            }
        }

        notifySlack("Created new persona '${request.name}'", ":robot_face:")

        val createdPersona = personaDao.findByPersonaId(personaId)
        if (createdPersona != null) {
            val personaWeights = personaWeightDao.findByPersonaId(personaId)
            val personaAttributes = personaAttributeDao.findByPersonaId(personaId)
            val response = createPersonaResponse {
                this.status = successStatus()
                this.persona = toProtoPersona(createdPersona, personaWeights, personaAttributes)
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
                request.generatedSummary.isBlank() -> "Generated summary cannot be empty"
                else -> null
            }
        if (error != null) throw ValidationException(error)
    }
}
