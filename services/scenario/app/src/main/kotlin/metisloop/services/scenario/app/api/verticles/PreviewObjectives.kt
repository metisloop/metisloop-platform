package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.model.api.client.ModelChatService
import metisloop.services.model.api.client.singleTextMessage
import metisloop.services.scenario.api.PreviewObjectivesRequest
import metisloop.services.scenario.api.PreviewObjectivesResponse
import metisloop.services.scenario.api.previewObjectivesResponse
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class PreviewObjectives(context: ScenarioContext) : BaseVerticle() {

    companion object {
        private const val PREVIEW_OBJECTIVES_TEMPLATE = "preview_objectives.peb"
    }

    private val modelServiceClient = context.modelServiceClient
    private val modelTemplateResolver = context.modelTemplateResolver

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(ScenarioConst.VerticleAddress.PREVIEW_OBJECTIVES_ADDRESS)
    }

    @MessageHandler
    suspend fun onPreviewObjectivesRequest(message: Message<PreviewObjectivesRequest>) {
        val request = message.body()
        logInfo("Received request to preview objectives for scenario: ${request.scenarioName}")

        validateRequest(request)

        val objectives = generateObjectives(request.scenarioName, request.scenarioDescription)

        message.reply(
            previewObjectivesResponse {
                this.status = successStatus()
                this.objectives.addAll(objectives)
            }
        )
    }

    private fun validateRequest(request: PreviewObjectivesRequest) {
        if (request.scenarioName.isNullOrBlank()) {
            throw ValidationException("Scenario name is required")
        }
        if (request.scenarioDescription.isNullOrBlank()) {
            throw jakarta.xml.bind.ValidationException("Scenario description is required")
        }
    }

    private suspend fun generateObjectives(
        scenarioName: String,
        scenarioDescription: String,
    ): List<PreviewObjectivesResponse.PreviewObjective> {
        val (modelSelection, prompt) =
            modelTemplateResolver.resolveTemplate(
                PREVIEW_OBJECTIVES_TEMPLATE,
                mapOf("scenarioName" to scenarioName, "scenarioDescription" to scenarioDescription),
            )
        val chatService = modelServiceClient.chatService()

        val response: ObjectivesList =
            chatService.runChatRequest(
                singleTextMessage(prompt),
                ModelChatService.ChatOptions(
                    modelProvider = modelSelection.vendor,
                    modelName = modelSelection.name,
                ),
            )

        return response.objectives.map { objective ->
            PreviewObjectivesResponse.PreviewObjective.newBuilder()
                .setGoal(objective.goal)
                .setAssertion(objective.assertion)
                .build()
        }
    }

    data class ObjectivesList(val objectives: List<ObjectiveData>)

    data class ObjectiveData(val goal: String, val assertion: String)
}
