package metisloop.workflows.flows.scenariosteps.steps

import metisloop.workflow.flows.shared.FlowServices

class ScenarioStepsSteps(flowServices: FlowServices) {
    val startScenarioSteps = StartScenarioSteps()
    val generateSteps = GenerateSteps(flowServices)
    val finishScenarioSteps = FinishScenarioSteps()
}
