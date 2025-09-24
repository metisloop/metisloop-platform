package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.v1.*

class StopBrowserAgentRun(val browserAgentRunner: BrowserAgentRunner) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        logInfo("Stopping browser agent run")

        browserAgentRunner.stopRun()

        // No events needed - the agentRunCompleted event should already have been emitted
        // by ProcessBrowserAgentRunStep when the run actually completed
        return emptyList()
    }
}
