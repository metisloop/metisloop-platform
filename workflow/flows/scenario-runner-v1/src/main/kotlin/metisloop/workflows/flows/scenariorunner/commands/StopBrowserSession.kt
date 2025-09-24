package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.browserAgentStopped

class StopBrowserSession(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        // Stop the browser session if it exists
        val sessionId = aggregate.progressState.browserSessionId
        if (sessionId.isNotEmpty()) {
            val browserService = nodeContext.browserAgentServiceClient.service()
            browserService.stopAgent(sessionId)
            logInfo("Browser session stopped: $sessionId")
        }

        return listOf(scenarioRunnerEvent { this.browserAgentStopped = browserAgentStopped {} })
    }
}
