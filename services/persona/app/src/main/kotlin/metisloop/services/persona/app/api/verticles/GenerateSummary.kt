package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.model.api.client.ModelChatService
import metisloop.services.model.api.client.singleTextMessage
import metisloop.services.persona.api.GenerateSummaryRequest
import metisloop.services.persona.api.generateSummaryResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.PersonaContext
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GenerateSummary(context: PersonaContext) : BaseVerticle() {

    companion object {
        private const val GENERATE_SUMMARY_TEMPLATE = "generate_summary.peb"
    }

    private val modelServiceClient = context.modelServiceClient
    private val modelTemplateResolver = context.modelTemplateResolver

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(PersonaConst.VerticleAddress.GENERATE_SUMMARY_ADDRESS)
    }

    @MessageHandler
    suspend fun onGenerateSummaryRequest(message: Message<GenerateSummaryRequest>) {
        val request = message.body()
        logInfo("Received request to generate summary for persona: $request")

        validateRequest(request)

        val summary =
            generateSummary(
                request.name,
                request.description,
                request.weightsList,
                request.attributesList,
            )

        message.reply(
            generateSummaryResponse {
                this.status = successStatus()
                this.summary = summary
            }
        )
    }

    private fun validateRequest(request: GenerateSummaryRequest) {
        if (request.name.isNullOrBlank()) {
            throw ValidationException("Persona name is required")
        }
        if (request.description.isNullOrBlank()) {
            throw ValidationException("Persona description is required")
        }
        if (request.weightsList.isNullOrEmpty()) {
            throw ValidationException("At least one persona weight is required")
        }
        if (request.attributesList.isNullOrEmpty()) {
            throw ValidationException("At least one persona attribute is required")
        }
    }

    private suspend fun generateSummary(
        personaName: String,
        personaDescription: String,
        weights: List<metisloop.services.persona.api.PersonaWeight>,
        attributes: List<metisloop.services.persona.api.Attribute>,
    ): String {
        val weightsJson =
            weights.joinToString("\n") { weight ->
                "- ${weight.name}: ${weight.weight}/100${if (weight.description.isNotBlank()) " - ${weight.description}" else ""}"
            }

        val attributesJson =
            attributes.joinToString("\n") { attribute ->
                "- ${attribute.attribute}: ${attribute.weight}/100 intensity"
            }

        val (modelSelection, prompt) =
            modelTemplateResolver.resolveTemplate(
                GENERATE_SUMMARY_TEMPLATE,
                mapOf(
                    "persona_name" to personaName,
                    "persona_description" to personaDescription,
                    "weights" to weightsJson,
                    "attributes" to attributesJson,
                ),
            )
        val chatService = modelServiceClient.chatService()

        val response: PersonaSummary =
            chatService.runChatRequest(
                singleTextMessage(prompt),
                ModelChatService.ChatOptions(
                    modelProvider = modelSelection.vendor,
                    modelName = modelSelection.name,
                ),
            )

        return response.summary.trim()
    }

    data class PersonaSummary(val summary: String)
}
