package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.getCurrentObjectiveStatus
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.stepStarted

class StartScenarioStep : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjectiveStatus = aggregate.getCurrentObjectiveStatus() ?: return emptyList()
        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveId = currentObjective.id

        // Find the next unexecuted step
        val step =
            currentObjectiveStatus.stepsList.firstOrNull { !it.executed } ?: return emptyList()

        add(
            scenarioRunnerEvent {
                this.stepStarted = stepStarted {
                    this.objectiveId = objectiveId
                    this.stepId = step.stepId
                    this.stepNumber = step.stepNumber
                }
            }
        )
    }
}
