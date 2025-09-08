package metisloop.workflows.flows.scenariorunner.steps

import metisloop.services.model.api.client.singleTextMessage
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.FlowServices
import metisloop.workflows.flows.scenariorunner.domain.*
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEventKt.stepsGenerated
import metisloop.workflows.flows.scenariorunner.getCurrentObjective

class GenerateExploratorySteps(private val flowServices: FlowServices) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveIndex = aggregate.currentObjectiveIndex

        // Only generate steps if current objective has no steps (exploratory mode)
        if (currentObjective.stepsCount > 0) return emptyList()

        val chatService = flowServices.modelServiceClient.chatService()

        val prompt = buildStepGenerationPrompt(currentObjective, aggregate.persona)

        val response: StepsResponse = chatService.runChatRequest(singleTextMessage(prompt))

        val generatedSteps =
            response.steps.map { step ->
                ScenarioRunnerEventKt.step {
                    this.name = step.name
                    this.description = step.description
                }
            }

        add(
            scenarioRunnerEvent {
                this.stepsGenerated = stepsGenerated {
                    this.objectiveIndex = objectiveIndex
                    this.generatedSteps.addAll(generatedSteps)
                }
            }
        )
    }

    private fun buildStepGenerationPrompt(
        objective: ScenarioRunnerAggregate.ScenarioObjective,
        persona: ScenarioRunnerAggregate.RunnerPersona,
    ): String {
        return """
        You are a test scenario generator. Generate detailed test steps for the following objective.
        
        Objective: ${objective.description}
        Validation Target: ${objective.validationTarget}
        
        Persona: ${persona.description}
        Traits: ${persona.traitsList.joinToString(", ")}
        
        Generate 3-5 specific, actionable test steps that a ${persona.description} would perform to validate this objective.
        Each step should be concrete and executable.
        
        For each step, provide:
        - name: A concise title for the step
        - description: A detailed description of what to do
        """
            .trimIndent()
    }
}

data class StepsResponse(val steps: List<Step>)

data class Step(val name: String, val description: String)
