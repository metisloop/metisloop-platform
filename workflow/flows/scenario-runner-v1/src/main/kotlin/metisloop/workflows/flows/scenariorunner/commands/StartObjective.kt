package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.*
import metisloop.workflows.flows.scenariorunner.model.*
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStarted

class StartObjective : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjectiveId = aggregate.getCurrentObjectiveId() ?: return emptyList()

        // Get objective details
        val currentObj = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveGoal = currentObj.goal
        val objectiveAssertion = currentObj.assertion

        add(
            scenarioRunnerEvent {
                this.objectiveStarted = objectiveStarted {
                    this.objectiveId = currentObjectiveId
                    this.objectiveGoal = objectiveGoal
                    this.objectiveAssertion = objectiveAssertion
                }
            }
        )
    }
}
