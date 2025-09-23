package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.scenarioFailed

class HandleScenarioError : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        add(
            scenarioRunnerEvent {
                this.scenarioFailed = scenarioFailed {
                    this.errorMessage = "Workflow error occurred"
                    this.errorStep = "Unknown step"
                    this.stackTrace = ""
                }
            }
        )
    }
}
