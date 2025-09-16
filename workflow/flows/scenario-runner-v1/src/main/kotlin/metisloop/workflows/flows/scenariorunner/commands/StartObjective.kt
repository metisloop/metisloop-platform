package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStarted

class StartObjective : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()

        add(
            scenarioRunnerEvent {
                this.objectiveStarted = objectiveStarted {
                    this.objectiveId = currentObjective.id
                    this.objectiveGoal = currentObjective.goal
                    this.objectiveAssertion = currentObjective.assertion
                }
            }
        )
    }
}
