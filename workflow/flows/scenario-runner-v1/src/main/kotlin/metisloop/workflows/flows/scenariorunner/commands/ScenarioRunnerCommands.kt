package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.flows.shared.NodeContext

class ScenarioRunnerCommands(private val nodeContext: NodeContext) {
    fun startScenarioRunner() = StartScenarioRunner()

    fun startBrowserAgent() = StartBrowserAgent(nodeContext)

    fun startObjective() = StartObjective()

    fun generateExploratorySteps() = GenerateExploratorySteps(nodeContext)

    fun publishRegressionSteps() = PublishRegressionSteps()

    fun startStep() = StartStep()

    fun runBrowserAgent() = RunBrowserAgent(nodeContext)

    fun completeStep() = CompleteStep()

    fun completeObjective() = CompleteObjective()

    fun stopBrowserAgent() = StopBrowserSession(nodeContext)

    fun finishScenarioRunner() = FinishScenarioRunner()

    fun handleScenarioError() = HandleScenarioError()

    fun startBrowserAgentRun() = StartBrowserAgentRun()

    fun handleAgentStep() = HandleAgentStep(nodeContext)
}
