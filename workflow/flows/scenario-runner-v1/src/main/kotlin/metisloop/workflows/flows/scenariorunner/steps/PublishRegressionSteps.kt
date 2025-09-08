package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.domain.*
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEventKt.stepPrepared
import metisloop.workflows.flows.scenariorunner.getCurrentObjective

class PublishRegressionSteps : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveId = currentObjective.id

        // Only publish steps if current objective has pre-defined steps (regression mode)
        if (currentObjective.stepsCount == 0) return emptyList()

        currentObjective.stepsList.forEach { step ->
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
