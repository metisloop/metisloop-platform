package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.flows.shared.FlowServices

class ScenarioRunnerSteps(private val flowServices: FlowServices) {
    fun startScenarioRunner() = StartScenarioRunner()

    fun startObjective() = StartObjective()

    fun generateExploratorySteps() = GenerateExploratorySteps(flowServices)

    fun publishRegressionSteps() = PublishRegressionSteps()

    fun startScenarioStep() = StartScenarioStep()

    fun completeScenarioStep() = CompleteScenarioStep()

    fun completeObjective() = CompleteObjective()

    fun finishScenarioRunner() = FinishScenarioRunner()

    fun handleScenarioError() = HandleScenarioError()
}
