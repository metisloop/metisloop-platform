package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.scenarioCompleted

class FinishScenarioRunner : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        // Calculate final statistics
        val totalObjectives = aggregate.totalObjectives
        val passedObjectives = aggregate.passedObjectives
        val totalSteps = aggregate.totalSteps
        val passedSteps = aggregate.passedSteps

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
