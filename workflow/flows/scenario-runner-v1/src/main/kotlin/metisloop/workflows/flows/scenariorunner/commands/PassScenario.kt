package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.scenarioPassed

class PassScenario(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        // Calculate final statistics from aggregate state
        val totalObjectives = aggregate.inputs.objectivesCount

        // Count passed objectives - since we only reach this point if all objectives passed
        val passedObjectives = aggregate.progressState.currentObjectiveIndex

        // Use the last objective result for step statistics
        val totalSteps = aggregate.lastObjectiveResult?.totalStepsForObjective ?: 0
        val passedSteps = aggregate.lastObjectiveResult?.stepsList?.count { it.passed } ?: 0

        add(
            scenarioRunnerEvent {
                this.scenarioPassed = scenarioPassed {
                    this.totalObjectives = totalObjectives
                    this.passedObjectives = passedObjectives
                    this.totalSteps = totalSteps
                    this.passedSteps = passedSteps
                }
            }
        )
    }
}
