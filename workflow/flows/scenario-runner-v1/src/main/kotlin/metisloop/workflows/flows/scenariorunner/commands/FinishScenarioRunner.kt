package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.scenarioCompleted

class FinishScenarioRunner : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        // Calculate final statistics from aggregate state
        val totalObjectives =
            when {
                aggregate.inputs.hasExplorativeObjectives() ->
                    aggregate.inputs.explorativeObjectives.objectivesCount
                aggregate.inputs.hasRegressionObjectives() ->
                    aggregate.inputs.regressionObjectives.objectivesCount
                else -> 0
            }

        // For now, we'll use simplified calculation
        // In a full implementation, you might want to track these through events or compute from
        // history
        val passedObjectives =
            if (aggregate.hasLastObjectiveResult() && aggregate.lastObjectiveResult.passed) 1 else 0
        val totalSteps = aggregate.lastObjectiveResult?.totalStepsForObjective ?: 0
        val passedSteps = aggregate.lastObjectiveResult?.stepsList?.count { it.passed } ?: 0

        // Simulation is successful if more than 50% of objectives passed
        val runnerSuccessful = passedObjectives > (totalObjectives / 2)

        add(
            scenarioRunnerEvent {
                this.scenarioCompleted = scenarioCompleted {
                    this.totalObjectives = totalObjectives
                    this.passedObjectives = passedObjectives
                    this.totalSteps = totalSteps
                    this.passedSteps = passedSteps
                    this.runnerSuccessful = runnerSuccessful
                }
            }
        )
    }
}
