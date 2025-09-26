package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.AgentEvent
import metisloop.workflow.flows.shared.NodeContext

/**
 * Factory for scenario runner workflow commands.
 *
 * Provides consistent naming and organization of commands used throughout the scenario runner
 * workflow execution.
 */
class ScenarioRunnerCommands(private val nodeContext: NodeContext) {
    private val browserAgentRunner = BrowserAgentRunner(nodeContext)

    // Scenario lifecycle commands
    fun startScenarioRunner() = StartScenarioRunner()

    fun finishScenarioRunner() = FinishScenarioRunner()

    fun handleScenarioError() = HandleScenarioError()

    // Browser agent session commands
    fun startBrowserAgent() = StartBrowserAgent(nodeContext)

    fun stopBrowserAgent() = StopBrowserSession(nodeContext)

    // Objective lifecycle commands
    fun startObjective() = StartObjective()

    fun completeObjective() = CompleteObjective()

    // Browser agent run commands (per-objective execution)
    fun startBrowserRun() = StartBrowserAgentRun(browserAgentRunner, nodeContext)

    fun stopBrowserRun() = StopBrowserAgentRun(browserAgentRunner)

    fun processBrowserRunStep() = ProcessBrowserAgentRunStep(browserAgentRunner)
}

class BrowserAgentRunner(context: NodeContext) {
    val browserAgentService = context.browserAgentServiceClient.service()

    var eventIterator: Iterator<AgentEvent>? = null

    fun startRun(sessionId: String, prompt: String) {
        eventIterator = browserAgentService.streamRunAgent<String>(sessionId, prompt)
    }

    fun isRunning() = eventIterator?.hasNext() ?: false

    fun nextEvent() = eventIterator?.next()!!

    fun stopRun() {
        eventIterator = null
    }
}
