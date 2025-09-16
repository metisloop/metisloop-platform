package metisloop.workflows.flows.objectivesteps.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.prompt.PromptRunner
import metisloop.workflow.flows.prompt.template.StepGenerationContext
import metisloop.workflow.flows.prompt.template.StepGenerationPromptTemplate
import metisloop.workflow.flows.prompt.template.StepsResponse
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.objectivesteps.v1.*

class GenerateSteps(private val nodeContext: NodeContext) :
    StepNodeVerticle<ObjectiveStepsAggregate, ObjectiveStepsEvent>() {

    override fun onStep(aggregate: ObjectiveStepsAggregate): List<ObjectiveStepsEvent> = buildList {
        val promptTemplate = StepGenerationPromptTemplate()
        val context =
            StepGenerationContext(
                objectiveDescription = aggregate.objectiveGoal,
                validationTarget = aggregate.validationTarget,
                personaDescription = aggregate.persona.description,
                personaTraits = aggregate.persona.traitsList,
            )

        val response: StepsResponse =
            PromptRunner.run(promptTemplate, context, nodeContext.modelServiceClient)

        val steps =
            response.steps.map { step ->
                ObjectiveStepsEvent.Step.newBuilder()
                    .setName(step.name)
                    .setDescription(step.description)
                    .build()
            }

        add(
            objectiveStepsEvent {
                this.stepsGenerated =
                    ObjectiveStepsEventKt.stepsGenerated { this.steps.addAll(steps) }
            }
        )
    }
}
