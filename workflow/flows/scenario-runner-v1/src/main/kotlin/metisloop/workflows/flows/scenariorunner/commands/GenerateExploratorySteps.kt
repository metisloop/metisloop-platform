package metisloop.workflows.flows.scenariorunner.commands

import metisloop.shared.lib.createUUID
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.prompt.PromptRunner
import metisloop.workflow.flows.prompt.template.StepGenerationContext
import metisloop.workflow.flows.prompt.template.StepGenerationPromptTemplate
import metisloop.workflow.flows.prompt.template.StepsResponse
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.stepPrepared

class GenerateExploratorySteps(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveId = currentObjective.id

        // Only generate steps if current objective has no steps (exploratory mode)
        if (currentObjective.stepsCount > 0) return emptyList()

        val promptTemplate = StepGenerationPromptTemplate()
        val context =
            StepGenerationContext(
                objectiveDescription = currentObjective.goal,
                validationTarget = currentObjective.assertion,
                personaDescription = aggregate.persona.description,
                personaTraits = aggregate.persona.traitsList,
            )

        val response: StepsResponse =
            PromptRunner.run(promptTemplate, context, nodeContext.modelServiceClient)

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
}
