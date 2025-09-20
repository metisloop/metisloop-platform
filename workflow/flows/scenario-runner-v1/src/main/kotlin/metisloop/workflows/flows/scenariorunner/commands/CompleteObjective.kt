package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.*
import metisloop.workflows.flows.scenariorunner.model.*
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveCompleted

class CompleteObjective : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjectiveId = aggregate.getCurrentObjectiveId() ?: return emptyList()

        // Get objective details
        val currentObj = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveGoal = currentObj.goal
        val objectiveAssertion = currentObj.assertion

        // For now, we'll compute step results from the last objective result if available
        // In a real implementation, you might want to track step results differently
        val lastResult = aggregate.lastObjectiveResult
        val passedSteps = lastResult?.stepsList?.count { it.passed } ?: 0
        val totalSteps = lastResult?.stepsCount ?: 0

        // Objective passes if more than 50% of steps passed
        val overallPassed = if (totalSteps > 0) passedSteps > (totalSteps / 2) else false

        add(
            scenarioRunnerEvent {
                this.objectiveCompleted = objectiveCompleted {
                    this.objectiveId = currentObjectiveId
                    this.objectiveGoal = objectiveGoal
                    this.objectiveAssertion = objectiveAssertion
                    this.overallPassed = overallPassed
                    this.totalSteps = totalSteps
                    this.passedSteps = passedSteps
                }
            }
        )
    }
}
