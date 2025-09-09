package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.flows.shared.lib.FlowServices

class ScenarioRunnerSteps(flowServices: FlowServices) {
    val initialize = InitializeScenarioRunner()
    val startObjective = StartObjective()
    val generateExploratorySteps = GenerateExploratorySteps(flowServices)
    val publishRegressionSteps = PublishRegressionSteps()
    val startStep = StartStep()
    val completeStep = CompleteStep()
    val completeObjective = CompleteObjective()
    val completeSimulation = CompleteSimulation()
    val handleScenarioError = HandleScenarioError()
}
