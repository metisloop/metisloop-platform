package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.client.BrowserAgentService
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.scenarioFailed

class HandleScenarioError(private val nodeContext: NodeContext) : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        // Clean up browser agent session if it exists
        val sessionId = aggregate.progressState.browserSessionId
        if (sessionId.isNotEmpty()) {
            try {
                val browserService = nodeContext.browserAgentServiceClient.service()
                browserService.stopAgent(sessionId)
                logInfo("Stopped browser agent session $sessionId due to error")
            } catch (e: Exception) {
                logError("Failed to stop browser agent session $sessionId: ${e.message}")
            }
        }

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
