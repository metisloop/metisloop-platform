package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.flows.shared.NodeContext

class ScenarioRunnerCommands(private val nodeContext: NodeContext) {
    fun startScenarioRunner() = StartScenarioRunner()

    fun startBrowserAgent() = StartBrowserAgent(nodeContext)

    fun startObjective() = StartObjective()

    fun completeObjective() = CompleteObjective()

    fun stopBrowserAgent() = StopBrowserSession(nodeContext)

    fun finishScenarioRunner() = FinishScenarioRunner()

    fun handleScenarioError() = HandleScenarioError()

    fun initiateBrowserAgentRun() = InitiateBrowserAgentRun()

    fun processBrowserAgentRunStep() = ProcessBrowserAgentRunStep(nodeContext)
}
