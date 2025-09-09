package metisloop.workflows.flows.scenariosteps.steps

import metisloop.services.model.api.client.singleTextMessage
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.lib.FlowServices
import metisloop.workflow.flows.shared.prompt.StepGenerationContext
import metisloop.workflow.flows.shared.prompt.StepGenerationPromptTemplate
import metisloop.workflows.flows.scenariosteps.domain.*

class GenerateStepsVerticle(private val flowServices: FlowServices) :
    StepNodeVerticle<ScenarioStepsAggregate, ScenarioStepsEvent>() {

    override fun onStep(aggregate: ScenarioStepsAggregate): List<ScenarioStepsEvent> = buildList {
        val chatService = flowServices.modelServiceClient.chatService()

        val promptTemplate = StepGenerationPromptTemplate()
        val context =
            StepGenerationContext(
                objectiveDescription = aggregate.objectiveDescription,
                validationTarget = aggregate.validationTarget,
                personaDescription = aggregate.persona.description,
                personaTraits = aggregate.persona.traitsList,
            )
        val prompt = promptTemplate.render(context)

        val response: StepsResponse = chatService.runChatRequest(singleTextMessage(prompt))

        val steps =
            response.steps.map { step ->
                ScenarioStepsEvent.Step.newBuilder()
                    .setName(step.name)
                    .setDescription(step.description)
                    .build()
            }

        add(
            scenarioStepsEvent {
                this.stepsGenerated =
                    ScenarioStepsEventKt.stepsGenerated { this.steps.addAll(steps) }
            }
        )
    }
}

data class StepsResponse(val steps: List<StepData>)

data class StepData(val name: String, val description: String)
