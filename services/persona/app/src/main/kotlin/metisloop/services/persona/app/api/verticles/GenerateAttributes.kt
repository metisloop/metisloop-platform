package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.model.api.client.ModelChatService
import metisloop.services.model.api.client.singleTextMessage
import metisloop.services.persona.api.Attribute
import metisloop.services.persona.api.GenerateAttributesRequest
import metisloop.services.persona.api.attribute
import metisloop.services.persona.api.generateAttributesResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.PersonaContext
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GenerateAttributes(context: PersonaContext) : BaseVerticle() {

    companion object {
        private const val GENERATE_ATTRIBUTES_TEMPLATE = "generate_attributes.peb"
    }

    private val modelServiceClient = context.modelServiceClient
    private val modelTemplateResolver = context.modelTemplateResolver

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(PersonaConst.VerticleAddress.GENERATE_ATTRIBUTES_ADDRESS)
    }

    @MessageHandler
    suspend fun onGenerateAttributesRequest(message: Message<GenerateAttributesRequest>) {
        val request = message.body()
        logInfo("Received request to generate attributes for persona: $request")

        validateRequest(request)

        val attributes = generateAttributes(request.name, request.description, request.weightsList)

        message.reply(
            generateAttributesResponse {
                this.status = successStatus()
                this.attributes.addAll(attributes)
            }
        )
    }

    private fun validateRequest(request: GenerateAttributesRequest) {
        if (request.name.isNullOrBlank()) {
            throw ValidationException("Persona name is required")
        }
        if (request.description.isNullOrBlank()) {
            throw ValidationException("Persona description is required")
        }
    }

    private suspend fun generateAttributes(
        personaName: String,
        personaDescription: String,
        weights: List<metisloop.services.persona.api.PersonaWeight>,
    ): List<Attribute> {
        val weightsJson =
            weights.joinToString("\n") { weight ->
                "- ${weight.name}: ${weight.description} (weight: ${weight.weight})"
            }

        val (modelSelection, prompt) =
            modelTemplateResolver.resolveTemplate(
                GENERATE_ATTRIBUTES_TEMPLATE,
                mapOf(
                    "persona_name" to personaName,
                    "persona_description" to personaDescription,
                    "weights" to weightsJson,
                ),
            )
        val chatService = modelServiceClient.chatService()

        val response: AttributesList =
            chatService.runChatRequest(
                singleTextMessage(prompt),
                ModelChatService.ChatOptions(
                    modelProvider = modelSelection.vendor,
                    modelName = modelSelection.name,
                ),
            )

        return response.attributes.map { attributeData ->
            attribute {
                this.attribute = attributeData.attribute
                this.weight = attributeData.weight
            }
        }
    }

    data class AttributesList(val attributes: List<AttributeData>)

    data class AttributeData(val attribute: String, val weight: Int)
}
