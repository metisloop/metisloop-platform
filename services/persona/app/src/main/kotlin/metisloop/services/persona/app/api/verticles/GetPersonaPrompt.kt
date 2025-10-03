package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.GetPersonaPromptRequest
import metisloop.services.persona.api.getPersonaPromptResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.PersonaContext
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GetPersonaPrompt(context: PersonaContext) : BaseVerticle() {

    private val personaDao = context.daoFactory.createPersonaDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(PersonaConst.VerticleAddress.GET_PERSONA_PROMPT_ADDRESS)
    }

    @MessageHandler
    suspend fun onGetPersonaPromptRequest(message: Message<GetPersonaPromptRequest>) {
        val request = message.body()
        logInfo("Received request to get persona prompt: $request")

        val validationError = validateGetPersonaPromptRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        val personaId = request.id

        val personaRecord =
            personaDao.findByPersonaId(personaId)
                ?: throw NotFoundException("Persona not found with ID: $personaId")

        val prompt =
            buildPersonaPrompt(
                generatedSummary = personaRecord.generatedSummary,
                extendedSummary = personaRecord.extendedSummary,
            )

        message.reply(
            getPersonaPromptResponse {
                this.status = successStatus()
                this.prompt = prompt
            }
        )
    }

    private fun validateGetPersonaPromptRequest(request: GetPersonaPromptRequest): String? {
        if (request.id.isBlank()) {
            return "ID cannot be empty"
        }
        return null
    }

    private fun buildPersonaPrompt(generatedSummary: String?, extendedSummary: String?): String {
        val parts = mutableListOf<String>()

        generatedSummary?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        extendedSummary?.takeIf { it.isNotBlank() }?.let { parts.add(it) }

        return parts.joinToString("\n\n")
    }
}
