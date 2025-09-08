package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.domain.*
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEventKt.stepsGenerated
import metisloop.workflows.flows.scenariorunner.getCurrentObjective

class PublishRegressionSteps : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveIndex = aggregate.currentObjectiveIndex

        // Only publish steps if current objective has pre-defined steps (regression mode)
        if (currentObjective.stepsCount == 0) return emptyList()

        val existingSteps =
            currentObjective.stepsList.map { step ->
                ScenarioRunnerEventKt.step {
                    this.name = step.name
                    this.description = step.description
                }
            }

        add(
            scenarioRunnerEvent {
                this.stepsGenerated = stepsGenerated {
                    this.objectiveIndex = objectiveIndex
                    this.generatedSteps.addAll(existingSteps)
                }
            }
        )
    }
}
