package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.domain.*
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEventKt.stepPrepared
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.getCurrentObjectiveStatus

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

        originalObjective.originalStepsList.forEach { step ->
            add(
                scenarioRunnerEvent {
                    this.stepPrepared = stepPrepared {
                        this.objectiveId = objectiveId
                        this.generatedStep =
                            ScenarioRunnerEventKt.step {
                                this.id = step.id
                                this.name = step.name
                                this.description = step.description
                            }
                    }
                }
            )
        }
    }
}
