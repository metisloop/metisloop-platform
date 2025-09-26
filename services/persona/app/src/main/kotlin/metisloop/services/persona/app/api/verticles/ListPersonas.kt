package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.ListPersonasRequest
import metisloop.services.persona.api.listPersonasResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.api.PersonaMapper
import metisloop.services.persona.db.PersonaDaoFactory
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ListPersonas(daoFactory: PersonaDaoFactory) : BaseVerticle() {

    private val personaDao = daoFactory.createPersonaDao()
    private val personaWeightDao = daoFactory.createPersonaWeightDao()
    private val personaAttributeDao = daoFactory.createPersonaAttributeDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(PersonaConst.VerticleAddress.LIST_PERSONAS_ADDRESS)
    }

    @MessageHandler
    suspend fun onListPersonasRequest(message: Message<ListPersonasRequest>) {
        val request = message.body()
        logInfo("Received request to list personas: $request")
        if (request.orgId.isNullOrBlank()) {
            throw ValidationException("Org id is required")
        }

        val personaRecords = personaDao.findAllByOrgId(request.orgId)
        val personas =
            personaRecords.map { record ->
                val weights = personaWeightDao.findByPersonaId(record.personaId ?: "")
                val attributes = personaAttributeDao.findByPersonaId(record.personaId ?: "")
                PersonaMapper.toProtoPersona(record, weights, attributes)
            }

        message.reply(
            listPersonasResponse {
                this.status = successStatus()
                this.personas.addAll(personas)
            }
        )
    }
}
