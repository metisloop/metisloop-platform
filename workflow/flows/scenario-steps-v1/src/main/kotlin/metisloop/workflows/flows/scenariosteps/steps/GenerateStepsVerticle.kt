package metisloop.workflows.flows.scenariosteps.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.prompt.PromptRunner
import metisloop.workflow.flows.prompt.template.StepGenerationContext
import metisloop.workflow.flows.prompt.template.StepGenerationPromptTemplate
import metisloop.workflow.flows.prompt.template.StepsResponse
import metisloop.workflow.flows.shared.FlowServices
import metisloop.workflows.flows.scenariosteps.domain.*

class GenerateStepsVerticle(private val flowServices: FlowServices) :
    StepNodeVerticle<ScenarioStepsAggregate, ScenarioStepsEvent>() {

    override fun onStep(aggregate: ScenarioStepsAggregate): List<ScenarioStepsEvent> = buildList {
        val promptTemplate = StepGenerationPromptTemplate()
        val context =
            StepGenerationContext(
                objectiveDescription = aggregate.objectiveDescription,
                validationTarget = aggregate.validationTarget,
                personaDescription = aggregate.persona.description,
                personaTraits = aggregate.persona.traitsList,
            )

        val response: StepsResponse =
            PromptRunner.run(promptTemplate, context, flowServices.modelServiceClient)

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
