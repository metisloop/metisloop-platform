package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.model.api.client.ModelChatService
import metisloop.services.model.api.client.singleTextMessage
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerAggregate
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.personaObjectiveStepThought
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerEvent

class GeneratePersonaObjectiveStepThinking(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    companion object {
        private const val PERSONA_OBJECTIVE_STEP_THINKING_TEMPLATE =
            "persona_objective_step_thinking.peb"
    }

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val currentObjective =
            aggregate.getCurrentObjective()
                ?: error("No current objective to generate step thinking for")

        val currentObjectiveIndex = aggregate.progressState.currentObjectiveIndex
        val currentObjectiveState = aggregate.objectiveStatesList[currentObjectiveIndex]

        // Get the last completed step (current step)
        val currentStep =
            currentObjectiveState.stepsList.lastOrNull()
                ?: error("No steps found in current objective")

        // Get the previous step (if exists)
        val previousStep =
            if (currentObjectiveState.stepsCount > 1) {
                currentObjectiveState.stepsList[currentObjectiveState.stepsCount - 2]
            } else {
                null
            }

        val thought = generateThought(aggregate, currentObjective, previousStep, currentStep)

        return listOf(
            scenarioRunnerEvent {
                personaObjectiveStepThought = personaObjectiveStepThought {
                    this.objectiveId = currentObjective.id
                    this.stepNumber = currentStep.stepNumber
                    this.thought = thought
                }
            }
        )
    }

    private fun generateThought(
        aggregate: ScenarioRunnerAggregate,
        currentObjective: ScenarioRunnerAggregate.ScenarioInputs.Objective,
        previousStep: ScenarioRunnerAggregate.ObjectiveStepState?,
        currentStep: ScenarioRunnerAggregate.ObjectiveStepState,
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
                    .ifEmpty { "No objectives completed yet." }
            } else {
                "No objectives completed yet."
            }

        // Build previous step details (if exists)
        val previousStepDetails =
            if (previousStep != null) {
                buildString {
                    appendLine("**Previous Step (#${previousStep.stepNumber})**:")
                    if (previousStep.hasThinking())
                        appendLine("- Thinking: ${previousStep.thinking}")
                    if (previousStep.hasPreviousGoalEvaluation())
                        appendLine("- Goal Evaluation: ${previousStep.previousGoalEvaluation}")
                    if (previousStep.hasMemoryUpdate())
                        appendLine("- Memory: ${previousStep.memoryUpdate}")
                    if (previousStep.hasNextGoal())
                        appendLine("- Next Goal: ${previousStep.nextGoal}")
                }
            } else {
                "This is the first step of this objective."
            }

        // Build current step details
        val currentStepDetails = buildString {
            appendLine("**Current Step (#${currentStep.stepNumber})**:")
            if (currentStep.hasThinking()) appendLine("- Thinking: ${currentStep.thinking}")
            if (currentStep.hasPreviousGoalEvaluation())
                appendLine("- Goal Evaluation: ${currentStep.previousGoalEvaluation}")
            if (currentStep.hasMemoryUpdate()) appendLine("- Memory: ${currentStep.memoryUpdate}")
            if (currentStep.hasNextGoal()) appendLine("- Next Goal: ${currentStep.nextGoal}")
        }

        val (modelSelection, prompt) =
            nodeContext.modelTemplateResolver.resolveTemplate(
                PERSONA_OBJECTIVE_STEP_THINKING_TEMPLATE,
                mapOf(
                    "scenario_name" to aggregate.inputs.name,
                    "scenario_description" to aggregate.inputs.description,
                    "completed_objectives" to completedObjectivesSummary,
                    "current_objective_goal" to currentObjective.goal,
                    "current_objective_assertion" to currentObjective.assertion,
                    "previous_step_details" to previousStepDetails,
                    "current_step_details" to currentStepDetails,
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
