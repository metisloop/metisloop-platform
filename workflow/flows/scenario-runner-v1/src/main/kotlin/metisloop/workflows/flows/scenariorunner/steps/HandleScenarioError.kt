package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.domain.*
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEventKt.scenarioError

class HandleScenarioError : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        add(
            scenarioRunnerEvent {
                this.scenarioError = scenarioError {
                    this.errorMessage = "Workflow error occurred"
                    this.errorStep = "Unknown step"
                    this.stackTrace = ""
                }
            }
        )
    }
}
