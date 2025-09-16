package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.getCurrentObjectiveStatus
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveCompleted

class CompleteObjective : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjectiveStatus = aggregate.getCurrentObjectiveStatus() ?: return emptyList()
        val objectiveId = currentObjectiveStatus.objectiveId

        // Calculate overall pass/fail for this objective
        val passedSteps = currentObjectiveStatus.stepsList.count { it.passed }
        val totalSteps = currentObjectiveStatus.stepsCount

        // Objective passes if more than 50% of steps passed
        val overallPassed = passedSteps > (totalSteps / 2)

        add(
            scenarioRunnerEvent {
                this.objectiveCompleted = objectiveCompleted {
                    this.objectiveId = objectiveId
                    this.objectiveGoal = currentObjectiveStatus.objectiveGoal
                    this.objectiveAssertion = currentObjectiveStatus.objectiveAssertion
                    this.overallPassed = overallPassed
                    this.totalSteps = totalSteps
                    this.passedSteps = passedSteps
                }
            }
        )
    }
}
