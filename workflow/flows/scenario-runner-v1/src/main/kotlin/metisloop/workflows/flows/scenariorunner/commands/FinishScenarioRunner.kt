package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.client.BrowserAgentService
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.scenarioCompleted

class FinishScenarioRunner(private val nodeContext: NodeContext) : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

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

        // Calculate final statistics from aggregate state
        val totalObjectives = aggregate.inputs.objectivesCount

        // For now, we'll use simplified calculation
        // In a full implementation, you might want to track these through events or compute from
        // history
        val passedObjectives =
            if (aggregate.hasLastObjectiveResult() && aggregate.lastObjectiveResult.passed) 1 else 0
        val totalSteps = aggregate.lastObjectiveResult?.totalStepsForObjective ?: 0
        val passedSteps = aggregate.lastObjectiveResult?.stepsList?.count { it.passed } ?: 0

        add(
            scenarioRunnerEvent {
                this.scenarioCompleted = scenarioCompleted {
                    this.totalObjectives = totalObjectives
                    this.passedObjectives = passedObjectives
                    this.totalSteps = totalSteps
                    this.passedSteps = passedSteps
                }
            }
        )
    }
}
