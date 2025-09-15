package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.flows.shared.NodeContext

class ScenarioRunnerSteps(private val nodeContext: NodeContext) {
    fun startScenarioRunner() = StartScenarioRunner()

    fun startObjective() = StartObjective()

    fun generateExploratorySteps() = GenerateExploratorySteps(nodeContext)

    fun publishRegressionSteps() = PublishRegressionSteps()

    fun startScenarioStep() = StartScenarioStep()

    fun completeScenarioStep() = CompleteScenarioStep()

    fun completeObjective() = CompleteObjective()

    fun finishScenarioRunner() = FinishScenarioRunner()

    fun handleScenarioError() = HandleScenarioError()
}
