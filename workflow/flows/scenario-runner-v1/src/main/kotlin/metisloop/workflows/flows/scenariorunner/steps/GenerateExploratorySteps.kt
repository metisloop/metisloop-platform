package metisloop.workflows.flows.scenariorunner.steps

import metisloop.services.model.api.client.singleTextMessage
import metisloop.shared.lib.createUUID
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.lib.FlowServices
import metisloop.workflow.flows.shared.prompt.StepGenerationContext
import metisloop.workflow.flows.shared.prompt.StepGenerationPromptTemplate
import metisloop.workflows.flows.scenariorunner.domain.*
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEventKt.stepPrepared
import metisloop.workflows.flows.scenariorunner.getCurrentObjective

class GenerateExploratorySteps(private val flowServices: FlowServices) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveId = currentObjective.id

        // Only generate steps if current objective has no steps (exploratory mode)
        if (currentObjective.stepsCount > 0) return emptyList()

        val chatService = flowServices.modelServiceClient.chatService()

        val promptTemplate = StepGenerationPromptTemplate()
        val context =
            StepGenerationContext(
                objectiveDescription = currentObjective.description,
                validationTarget = currentObjective.validationTarget,
                personaDescription = aggregate.persona.description,
                personaTraits = aggregate.persona.traitsList,
            )
        val prompt = promptTemplate.render(context)

        val response: StepsResponse = chatService.runChatRequest(singleTextMessage(prompt))

        response.steps.forEach { step ->
            add(
                scenarioRunnerEvent {
                    this.stepPrepared = stepPrepared {
                        this.objectiveId = objectiveId
                        this.generatedStep =
                            ScenarioRunnerEventKt.step {
                                this.id = createUUID()
                                this.name = step.name
                                this.description = step.description
                            }
                    }
                }
            )
        }
    }
}

data class StepsResponse(val steps: List<Step>)

data class Step(val name: String, val description: String)
