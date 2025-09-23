package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.browserAgentRunStarted

class StartBrowserAgentRun : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        logInfo("Starting browser agent run for current objective")

        val browserAgentRunStartedEvent = scenarioRunnerEvent {
            this.browserAgentRunStarted = browserAgentRunStarted {}
        }

        return listOf(browserAgentRunStartedEvent)
    }
}
