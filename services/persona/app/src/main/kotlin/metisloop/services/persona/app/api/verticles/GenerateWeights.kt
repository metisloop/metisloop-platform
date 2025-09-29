package metisloop.services.persona.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.model.api.client.ModelChatService
import metisloop.services.model.api.client.singleTextMessage
import metisloop.services.persona.api.GenerateWeightsRequest
import metisloop.services.persona.api.PersonaWeight
import metisloop.services.persona.api.generateWeightsResponse
import metisloop.services.persona.api.personaWeight
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.PersonaContext
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GenerateWeights(context: PersonaContext) : BaseVerticle() {

    companion object {
        private const val GENERATE_WEIGHTS_TEMPLATE = "generate_weights.peb"
    }

    private val modelServiceClient = context.modelServiceClient
    private val modelTemplateResolver = context.modelTemplateResolver

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(PersonaConst.VerticleAddress.GENERATE_WEIGHTS_ADDRESS)
    }

    @MessageHandler
    suspend fun onGenerateWeightsRequest(message: Message<GenerateWeightsRequest>) {
        val request = message.body()
        logInfo("Received request to generate weights for persona: $request")

        validateRequest(request)

        val weights = generateWeights(request.name, request.description, request.weightDetailsList)

        message.reply(
            generateWeightsResponse {
                this.status = successStatus()
                this.weights.addAll(weights)
            }
        )
    }

    private fun validateRequest(request: GenerateWeightsRequest) {
        if (request.name.isNullOrBlank()) {
            throw ValidationException("Persona name is required")
        }
        if (request.description.isNullOrBlank()) {
            throw ValidationException("Persona description is required")
        }
        if (request.weightDetailsList.isNullOrEmpty()) {
            throw ValidationException("At least one weight detail is required")
        }
    }

    private suspend fun generateWeights(
        personaName: String,
        personaDescription: String,
        weightDetails: List<GenerateWeightsRequest.WeightDetail>,
    ): List<PersonaWeight> {
        val weightDetailsJson =
            weightDetails.joinToString("\n") { detail ->
                "- ${detail.name}: ${detail.description ?: "No description provided"}"
            }

        val (modelSelection, prompt) =
            modelTemplateResolver.resolveTemplate(
                GENERATE_WEIGHTS_TEMPLATE,
                mapOf(
                    "persona_name" to personaName,
                    "persona_description" to personaDescription,
                    "weight_details" to weightDetailsJson,
                ),
            )
        val chatService = modelServiceClient.chatService()

        val response: WeightsList =
            chatService.runChatRequest(
                singleTextMessage(prompt),
                ModelChatService.ChatOptions(
                    modelProvider = modelSelection.vendor,
                    modelName = modelSelection.name,
                ),
            )

        return response.weights.map { weightData ->
            personaWeight {
                this.name = weightData.name
                this.description = weightData.description
                this.weight = weightData.weight
            }
        }
    }

    data class WeightsList(val weights: List<WeightData>)

    data class WeightData(val name: String, val description: String, val weight: Int)
}
