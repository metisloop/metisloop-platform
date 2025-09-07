package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.domain.*
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEventKt.objectiveCompleted
import metisloop.workflows.flows.scenariorunner.getCurrentObjectiveStatus

class CompleteObjective : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjectiveStatus = aggregate.getCurrentObjectiveStatus() ?: return emptyList()
        val objectiveIndex = aggregate.currentObjectiveIndex

        // Calculate overall pass/fail for this objective
        val passedSteps = currentObjectiveStatus.stepsList.count { it.passed }
        val totalSteps = currentObjectiveStatus.stepsCount

        // Objective passes if more than 50% of steps passed
        val overallPassed = passedSteps > (totalSteps / 2)

        add(
            scenarioRunnerEvent {
                this.objectiveCompleted = objectiveCompleted {
                    this.objectiveIndex = objectiveIndex
                    this.objectiveDescription = currentObjectiveStatus.objectiveDescription
                    this.overallPassed = overallPassed
                    this.totalSteps = totalSteps
                    this.passedSteps = passedSteps
                }
            }
        )
    }
}
