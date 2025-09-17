package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.*
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStarted

class StartObjective : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjectiveId = aggregate.getCurrentObjectiveId() ?: return emptyList()

        // Get objective details based on type
        val (objectiveGoal, objectiveAssertion) =
            when {
                aggregate.isRegression() -> {
                    val obj = aggregate.getCurrentRegressionObjective() ?: return emptyList()
                    obj.goal to obj.assertion
                }
                aggregate.isExploratory() -> {
                    val obj = aggregate.getCurrentExplorativeObjective() ?: return emptyList()
                    obj.goal to obj.assertion
                }
                else -> return emptyList()
            }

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
