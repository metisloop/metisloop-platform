package metisloop.workflows.flows.scenariosteps.steps

import metisloop.workflow.flows.shared.NodeContext

class ScenarioStepsSteps(private val nodeContext: NodeContext) {
    fun startScenarioStep() = StartScenarioSteps()

    fun generateStep() = GenerateSteps(nodeContext)

    fun finishScenarioStep() = FinishScenarioSteps()
}
