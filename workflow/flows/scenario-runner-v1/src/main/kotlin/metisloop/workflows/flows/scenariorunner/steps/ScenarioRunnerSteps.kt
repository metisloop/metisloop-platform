package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.flows.shared.FlowServices

class ScenarioRunnerSteps(flowServices: FlowServices) {
    val initialize = InitializeScenarioRunner()
    val startObjective = StartObjective()
    val generateExploratorySteps = GenerateExploratorySteps(flowServices)
    val publishRegressionSteps = PublishRegressionSteps()
    val executeStep = ExecuteStep()
    val completeObjective = CompleteObjective()
    val completeSimulation = CompleteSimulation()
    val handleScenarioError = HandleScenarioError()
}
