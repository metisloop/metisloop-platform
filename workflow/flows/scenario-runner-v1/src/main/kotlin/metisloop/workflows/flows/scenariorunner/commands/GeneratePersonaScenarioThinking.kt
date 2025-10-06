package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.model.api.client.ModelChatService
import metisloop.services.model.api.client.singleTextMessage
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerAggregate
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.personaScenarioThinking
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerEvent

class GeneratePersonaScenarioThinking(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    companion object {
        private const val PERSONA_SCENARIO_THINKING_TEMPLATE = "persona_scenario_thinking.peb"
    }

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val thinking = generateThinking(aggregate)

        return listOf(
            scenarioRunnerEvent {
                personaScenarioThinking = personaScenarioThinking { this.thinking = thinking }
            }
        )
    }

    private fun generateThinking(aggregate: ScenarioRunnerAggregate): String {
        val objectivesSummary =
            aggregate.inputs.objectivesList.joinToString("\n") { objective ->
                "- ${objective.goal} (Assertion: ${objective.assertion})"
            }

        val (modelSelection, prompt) =
            nodeContext.modelTemplateResolver.resolveTemplate(
                PERSONA_SCENARIO_THINKING_TEMPLATE,
                mapOf(
                    "scenario_name" to aggregate.inputs.name,
                    "scenario_description" to aggregate.inputs.description,
                    "objectives" to objectivesSummary,
                    "persona_prompt" to aggregate.inputs.persona.personaPrompt,
                ),
            )

        val chatService = nodeContext.modelServiceClient.chatService()

        val response: ThinkingResponse =
            chatService.runChatRequest(
                singleTextMessage(prompt),
                ModelChatService.ChatOptions(
                    modelProvider = modelSelection.vendor,
                    modelName = modelSelection.name,
                ),
            )

        return response.thinking.trim()
    }

    private data class ThinkingResponse(val thinking: String)
}
