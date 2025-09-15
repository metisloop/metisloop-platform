package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.browserSessionStopped

class StopBrowserSession(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        // Stop the browser session if it exists
        if (aggregate.browserSessionId.isNotEmpty()) {
            val browserService = nodeContext.browserUseServiceClient.service()
            browserService.stopAgent(aggregate.browserSessionId)
            logInfo("Browser session stopped: ${aggregate.browserSessionId}")
        }

        return listOf(scenarioRunnerEvent { this.browserSessionStopped = browserSessionStopped {} })
    }
}
