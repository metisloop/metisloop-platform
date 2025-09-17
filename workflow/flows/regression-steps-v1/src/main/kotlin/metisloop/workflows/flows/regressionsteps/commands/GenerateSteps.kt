package metisloop.workflows.flows.regressionsteps.commands

import metisloop.services.model.api.client.singleTextMessage
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.prompt.TemplateEngine
import metisloop.workflows.flows.regressionsteps.v1.RegressionStepsAggregate
import metisloop.workflows.flows.regressionsteps.v1.RegressionStepsEvent
import metisloop.workflows.flows.regressionsteps.v1.RegressionStepsEventKt
import metisloop.workflows.flows.regressionsteps.v1.regressionStepsEvent

private const val PROMPT_TEMPLATE = "GenerateRegressionSteps"

class GenerateSteps(private val nodeContext: NodeContext) :
    StepNodeVerticle<RegressionStepsAggregate, RegressionStepsEvent>() {

    override fun onStep(aggregate: RegressionStepsAggregate): List<RegressionStepsEvent> =
        buildList {
            val prompt =
                TemplateEngine.render(PROMPT_TEMPLATE) {
                    listOf(
                        "objectiveGoal" to aggregate.objectiveGoal,
                        "objectiveAssertion" to aggregate.objectiveAssertion,
                        "personaDescription" to aggregate.persona.description,
                        "personaTraits" to
                            aggregate.persona.traitsList.joinToString { it.toString() },
                    )
                }

            val chatService = nodeContext.modelServiceClient.chatService()

            val response: StepsResponse = chatService.runChatRequest(singleTextMessage(prompt))

            val steps =
                response.steps.map { step ->
                    RegressionStepsEvent.Step.newBuilder()
                        .setName(step.name)
                        .setDescription(step.description)
                        .build()
                }

            add(
                regressionStepsEvent {
                    this.stepsGenerated =
                        RegressionStepsEventKt.stepsGenerated { this.steps.addAll(steps) }
                }
            )
        }

    private data class StepsResponse(val steps: List<Step>)

    private data class Step(val name: String, val description: String)
}
