package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.flows.shared.NodeContext

class ScenarioRunnerCommands(private val nodeContext: NodeContext) {
    fun startScenarioRunner() = StartScenarioRunner()

    fun createBrowserSession() = CreateBrowserSession(nodeContext)

    fun startObjective() = StartObjective()

    fun generateExploratorySteps() = GenerateExploratorySteps(nodeContext)

    fun publishRegressionSteps() = PublishRegressionSteps()

    fun startStep() = StartStep()

    fun runBrowserAgent() = RunBrowserAgent(nodeContext)

    fun completeStep() = CompleteStep()

    fun completeObjective() = CompleteObjective()

    fun stopBrowserSession() = StopBrowserSession(nodeContext)

    fun finishScenarioRunner() = FinishScenarioRunner()

    fun handleScenarioError() = HandleScenarioError()
}
