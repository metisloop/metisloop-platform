package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.scenarioFailed

class FailScenario(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        // Extract error message from the failed objective if available
        val errorMessage =
            if (aggregate.hasLastObjectiveResult() && !aggregate.lastObjectiveResult.passed) {
                aggregate.lastObjectiveResult.objectiveGoal +
                    " - " +
                    (aggregate.lastObjectiveResult.stepsList.find { !it.passed }?.resultMessage
                        ?: "Objective failed")
            } else {
                "One or more objectives failed"
            }

        val errorStep =
            if (aggregate.hasLastObjectiveResult()) {
                "Objective: ${aggregate.lastObjectiveResult.objectiveId}"
            } else {
                "Unknown objective"
            }

        add(
            scenarioRunnerEvent {
                this.scenarioFailed = scenarioFailed {
                    this.errorMessage = errorMessage
                    this.errorStep = errorStep
                    this.stackTrace = ""
                }
            }
        )
    }
}
