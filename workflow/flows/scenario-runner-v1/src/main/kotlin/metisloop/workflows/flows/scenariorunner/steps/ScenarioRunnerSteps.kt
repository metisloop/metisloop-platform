package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.flows.shared.FlowServices

class ScenarioRunnerSteps(flowServices: FlowServices) {
    val startScenarioRunner = StartScenarioRunner()
    val startObjective = StartObjective()
    val generateExploratorySteps = GenerateExploratorySteps(flowServices)
    val publishRegressionSteps = PublishRegressionSteps()
    val startScenarioStep = StartScenarioStep()
    val completeScenarioStep = CompleteScenarioStep()
    val completeObjective = CompleteObjective()
    val finishScenarioRunner = FinishScenarioRunner()
    val handleScenarioError = HandleScenarioError()
}
