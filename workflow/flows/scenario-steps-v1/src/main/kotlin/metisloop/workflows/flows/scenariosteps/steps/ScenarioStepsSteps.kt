package metisloop.workflows.flows.scenariosteps.steps

import metisloop.workflow.flows.shared.lib.FlowServices

class ScenarioStepsSteps(flowServices: FlowServices) {
    val startFlow = StartFlowVerticle()
    val generateSteps = GenerateStepsVerticle(flowServices)
    val finishFlow = FinishFlowVerticle()
}
