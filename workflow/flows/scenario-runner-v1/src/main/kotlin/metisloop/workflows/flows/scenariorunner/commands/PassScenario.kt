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

        // Sum all steps from all objective results
        val totalSteps = aggregate.objectiveResultsList.sumOf { it.totalStepsForObjective }
        // Since we don't track individual step results, assume all steps passed if objective passed
        val passedSteps = totalSteps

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
