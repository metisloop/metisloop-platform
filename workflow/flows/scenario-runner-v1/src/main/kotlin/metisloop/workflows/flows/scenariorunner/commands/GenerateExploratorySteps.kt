package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.model.api.client.singleTextMessage
import metisloop.shared.lib.createUUID
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.prompt.TemplateEngine
import metisloop.workflows.flows.scenariorunner.*
import metisloop.workflows.flows.scenariorunner.model.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerAggregate
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.stepPrepared
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerEvent

private const val PROMPT_TEMPLATE = "GenerateExploratorySteps"

class GenerateExploratorySteps(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        // Only generate steps for exploratory scenarios
        if (!aggregate.isExploratory()) return emptyList()

        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveId = currentObjective.id

        // Only generate steps if we haven't already prepared steps for this objective
        if (aggregate.hasPreparedSteps()) return emptyList()

        val prompt =
            TemplateEngine.render(PROMPT_TEMPLATE) {
                listOf(
                    "objectiveGoal" to currentObjective.goal,
                    "objectiveAssertion" to currentObjective.assertion,
                    "personaDescription" to aggregate.inputs.persona.description,
                    "personaTraits" to
                        aggregate.inputs.persona.traitsList.joinToString { it.toString() },
                )
            }

        val chatService = nodeContext.modelServiceClient.chatService()

        val response: StepsResponse = chatService.runChatRequest(singleTextMessage(prompt))

        response.steps.forEachIndexed { index, step ->
            val stepId = createUUID()
            add(
                scenarioRunnerEvent {
                    this.stepPrepared = stepPrepared {
                        this.objectiveId = objectiveId
                        this.stepId = stepId
                        this.stepNumber = index + 1
                        this.generatedStep =
                            ScenarioRunnerEventKt.step {
                                this.id = stepId
                                this.name = step.name
                                this.description = step.description
                                this.stepNumber = index + 1
                            }
                    }
                }
            )
        }
    }

    private data class StepsResponse(val steps: List<Step>)

    private data class Step(val name: String, val description: String)
}
