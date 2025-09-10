package metisloop.workflows.flows.scenariosteps.steps

import metisloop.workflow.flows.shared.FlowServices

class ScenarioStepsSteps(private val flowServices: FlowServices) {
    fun startScenarioStep() = StartScenarioSteps()

    fun generateStep() = GenerateSteps(flowServices)

    fun finishScenarioStep() = FinishScenarioSteps()
}
