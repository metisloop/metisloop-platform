package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.stepPrepared

class PublishRegressionSteps : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveId = currentObjective.id

        // Only publish steps for regression scenarios
        if (aggregate.scenarioType != ScenarioType.REGRESSION) return emptyList()

        // Find the original regression objective with steps for the CURRENT objective only
        val originalObjective =
            aggregate.originalRegressionObjectivesList.find { it.objectiveId == objectiveId }
                ?: return emptyList()

        originalObjective.originalStepsList.forEachIndexed { index, step ->
            add(
                scenarioRunnerEvent {
                    this.stepPrepared = stepPrepared {
                        this.objectiveId = objectiveId
                        this.stepId = step.id
                        this.stepNumber = index + 1
                        this.generatedStep =
                            ScenarioRunnerEventKt.step {
                                this.id = step.id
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
