package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.domain.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerAggregate
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStarted
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerEvent

class StartObjective : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        // Get objective details
        val currentObj = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveGoal = currentObj.goal
        val objectiveAssertion = currentObj.assertion

        add(
            scenarioRunnerEvent {
                this.objectiveStarted = objectiveStarted {
                    this.objectiveId = currentObj.id
                    this.objectiveGoal = objectiveGoal
                    this.objectiveAssertion = objectiveAssertion
                }
            }
        )
    }
}
