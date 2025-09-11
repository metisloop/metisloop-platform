package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.flows.shared.NodeConext

class ScenarioRunnerSteps(private val nodeConext: NodeConext) {
    fun startScenarioRunner() = StartScenarioRunner()

    fun startObjective() = StartObjective()

    fun generateExploratorySteps() = GenerateExploratorySteps(nodeConext)

    fun publishRegressionSteps() = PublishRegressionSteps()

    fun startScenarioStep() = StartScenarioStep()

    fun completeScenarioStep() = CompleteScenarioStep()

    fun completeObjective() = CompleteObjective()

    fun finishScenarioRunner() = FinishScenarioRunner()

    fun handleScenarioError() = HandleScenarioError()
}
