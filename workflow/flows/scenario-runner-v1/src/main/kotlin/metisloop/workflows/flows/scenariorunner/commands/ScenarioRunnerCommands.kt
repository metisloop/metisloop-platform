package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseruse.api.AgentEvent
import metisloop.workflow.flows.shared.NodeContext

class ScenarioRunnerCommands(private val nodeContext: NodeContext) {
    private val browserAgentRunner = BrowserAgentRunner(nodeContext)

    fun startScenarioRunner() = StartScenarioRunner()

    fun startBrowserAgent() = StartBrowserAgent(nodeContext)

    fun startObjective() = StartObjective()

    fun completeObjective() = CompleteObjective()

    fun stopBrowserAgent() = StopBrowserSession(nodeContext)

    fun finishScenarioRunner() = FinishScenarioRunner()

    fun handleScenarioError() = HandleScenarioError()

    fun startBrowserAgentRun() = StartBrowserAgentRun(browserAgentRunner)

    fun stopBrowserAgentRun() = StopBrowserAgentRun(browserAgentRunner)

    fun processBrowserAgentRunEvent() = ProcessBrowserAgentRunStep(browserAgentRunner)
}

class BrowserAgentRunner(context: NodeContext) {
    val browserUseService = context.browserUseServiceClient.service()

    var eventIterator: Iterator<AgentEvent>? = null

    fun startRun(sessionId: String, prompt: String) {
        eventIterator = browserUseService.streamRunAgent<String>(sessionId, prompt)
    }

    fun isRunning() = eventIterator?.hasNext() ?: false

    fun nextEvent() = eventIterator?.next()!!

    fun stopRun() {
        eventIterator = null
    }
}
