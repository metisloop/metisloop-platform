package metisloop.workflows.flows.scenariorunner.steps

import metisloop.shared.lib.createUUID
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.prompt.PromptRunner
import metisloop.workflow.flows.prompt.template.StepGenerationContext
import metisloop.workflow.flows.prompt.template.StepGenerationPromptTemplate
import metisloop.workflow.flows.prompt.template.StepsResponse
import metisloop.workflow.flows.shared.FlowServices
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

        val promptTemplate = StepGenerationPromptTemplate()
        val context =
            StepGenerationContext(
                objectiveDescription = currentObjective.description,
                validationTarget = currentObjective.validationTarget,
                personaDescription = aggregate.persona.description,
                personaTraits = aggregate.persona.traitsList,
            )

        val response: StepsResponse =
            PromptRunner.run(promptTemplate, context, flowServices.modelServiceClient)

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
