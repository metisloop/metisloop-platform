package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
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

    private val modelServiceClient = context.modelServiceClient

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
        val prompt = buildPrompt(scenarioName, scenarioDescription)
        val chatService = modelServiceClient.chatService()

        val response: ObjectivesList = chatService.runChatRequest(singleTextMessage(prompt))

        return response.objectives.map { objective ->
            PreviewObjectivesResponse.PreviewObjective.newBuilder()
                .setGoal(objective.goal)
                .setAssertion(objective.assertion)
                .build()
        }
    }

    private fun buildPrompt(scenarioName: String, scenarioDescription: String): String {
        return """
            You are an AI assistant that helps generate test objectives for UI testing scenarios.

            Given a scenario name and description, generate 3-5 specific test objectives that would comprehensively test the functionality described.

            Scenario Name: $scenarioName
            Scenario Description: $scenarioDescription

            For each objective, provide:
            - A clear, specific goal describing what action should be performed
            - An assertion describing what should be verified after the action

            Make sure each objective is:
            1. Specific and actionable
            2. Relevant to the scenario description
            3. Includes both a clear goal and a verifiable assertion
            4. Covers different aspects of the functionality being tested
        """
            .trimIndent()
    }

    data class ObjectivesList(val objectives: List<ObjectiveData>)

    data class ObjectiveData(val goal: String, val assertion: String)
}
