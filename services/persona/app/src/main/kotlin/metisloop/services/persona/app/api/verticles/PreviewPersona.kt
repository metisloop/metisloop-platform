package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.model.api.client.singleTextMessage
import metisloop.services.persona.api.Attribute
import metisloop.services.persona.api.PreviewPersonaRequest
import metisloop.services.persona.api.attribute
import metisloop.services.persona.api.previewPersonaResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.PersonaContext
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class PreviewPersona(context: PersonaContext) : BaseVerticle() {

    companion object {
        private const val PREVIEW_PERSONA_TEMPLATE = "preview_persona.peb"
    }

    private val modelServiceClient = context.modelServiceClient
    private val modelTemplateResolver = context.modelTemplateResolver

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(PersonaConst.VerticleAddress.PREVIEW_PERSONA_ADDRESS)
    }

    @MessageHandler
    suspend fun onPreviewPersonaRequest(message: Message<PreviewPersonaRequest>) {
        val request = message.body()
        logInfo("Received request to preview persona: $request")

        validateRequest(request)

        val attributes = generateAttributes(request.name, request.description, request.weightsList)

        message.reply(
            previewPersonaResponse {
                this.status = successStatus()
                this.attributes.addAll(attributes)
            }
        )
    }

    private fun validateRequest(request: PreviewPersonaRequest) {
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

        val prompt =
            modelTemplateResolver.resolveTemplate(
                PREVIEW_PERSONA_TEMPLATE,
                mapOf(
                    "persona_name" to personaName,
                    "persona_description" to personaDescription,
                    "weights" to weightsJson,
                ),
            )
        val chatService = modelServiceClient.chatService()

        val response: AttributesList = chatService.runChatRequest(singleTextMessage(prompt))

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
