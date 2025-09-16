package metisloop.workflows.flows.objectivesteps.commands

import metisloop.services.model.api.client.singleTextMessage
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.prompt.TemplateEngine
import metisloop.workflows.flows.objectivesteps.v1.ObjectiveStepsAggregate
import metisloop.workflows.flows.objectivesteps.v1.ObjectiveStepsEvent
import metisloop.workflows.flows.objectivesteps.v1.ObjectiveStepsEventKt
import metisloop.workflows.flows.objectivesteps.v1.objectiveStepsEvent

private const val PROMPT_TEMPLATE = "GenerateRegressionSteps"

class GenerateSteps(private val nodeContext: NodeContext) :
    StepNodeVerticle<ObjectiveStepsAggregate, ObjectiveStepsEvent>() {

    override fun onStep(aggregate: ObjectiveStepsAggregate): List<ObjectiveStepsEvent> = buildList {
        val prompt =
            TemplateEngine.render(PROMPT_TEMPLATE) {
                listOf(
                    "objectiveGoal" to aggregate.objectiveGoal,
                    "objectiveAssertion" to aggregate.validationTarget,
                    "personaDescription" to aggregate.persona.description,
                    "personaTraits" to aggregate.persona.traitsList.joinToString { it.toString() },
                )
            }

        val chatService = nodeContext.modelServiceClient.chatService()

        val response: StepsResponse = chatService.runChatRequest(singleTextMessage(prompt))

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

    private data class StepsResponse(val steps: List<Step>)

    private data class Step(val name: String, val description: String)
}
