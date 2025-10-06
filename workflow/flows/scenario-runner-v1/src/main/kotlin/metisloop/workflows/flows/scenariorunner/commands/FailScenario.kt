package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.scenarioFailed

class FailScenario(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        // Find the first failed objective from the results list
        val failedObjective = aggregate.objectiveResultsList.firstOrNull { !it.passed }

        val errorMessage =
            if (failedObjective != null) {
                "Objective failed: ${failedObjective.objectiveGoal}"
            } else {
                "One or more objectives failed"
            }

        val errorStep =
            if (failedObjective != null) {
                "Objective: ${failedObjective.objectiveId}"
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
