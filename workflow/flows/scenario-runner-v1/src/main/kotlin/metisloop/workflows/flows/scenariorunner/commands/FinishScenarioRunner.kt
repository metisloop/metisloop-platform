package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.v1.*

class FinishScenarioRunner(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        // Clean up browser agent session
        val sessionId = aggregate.progressState.browserSessionId
        if (sessionId.isNotEmpty()) {
            try {
                val browserService = nodeContext.browserAgentServiceClient.service()
                browserService.stopAgent(sessionId)
                logInfo("Stopped browser agent session $sessionId")
            } catch (e: Exception) {
                logError("Failed to stop browser agent session $sessionId: ${e.message}")
            }
        }
    }
}
