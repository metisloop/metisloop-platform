package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.model.api.client.ModelChatService
import metisloop.services.model.api.client.singleTextMessage
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerAggregate
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.personaObjectiveThought
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerEvent

class GeneratePersonaObjectiveThinking(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    companion object {
        private const val PERSONA_OBJECTIVE_THINKING_TEMPLATE = "persona_objective_thinking.peb"
    }

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val currentObjective =
            aggregate.getCurrentObjective()
                ?: error("No current objective to generate thinking for")

        val thought = generateThought(aggregate, currentObjective)

        return listOf(
            scenarioRunnerEvent {
                personaObjectiveThought = personaObjectiveThought {
                    this.objectiveId = currentObjective.id
                    this.thought = thought
                }
            }
        )
    }

    private fun generateThought(
        aggregate: ScenarioRunnerAggregate,
        currentObjective: ScenarioRunnerAggregate.ScenarioInputs.Objective,
    ): String {
        // Build summary of completed objectives
        val completedObjectivesSummary =
            if (aggregate.objectiveStatesCount > 0) {
                aggregate.objectiveStatesList
                    .filter { it.completed }
                    .joinToString("\n") { state ->
                        val status = if (state.passed) "✓ COMPLETED" else "✗ FAILED"
                        "- [$status] ${state.objectiveGoal}"
                    }
                    .ifEmpty { "No objectives completed yet - this is your first objective." }
            } else {
                "No objectives completed yet - this is your first objective."
            }

        val (modelSelection, prompt) =
            nodeContext.modelTemplateResolver.resolveTemplate(
                PERSONA_OBJECTIVE_THINKING_TEMPLATE,
                mapOf(
                    "scenario_name" to aggregate.inputs.name,
                    "scenario_description" to aggregate.inputs.description,
                    "completed_objectives" to completedObjectivesSummary,
                    "current_objective_goal" to currentObjective.goal,
                    "current_objective_assertion" to currentObjective.assertion,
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
