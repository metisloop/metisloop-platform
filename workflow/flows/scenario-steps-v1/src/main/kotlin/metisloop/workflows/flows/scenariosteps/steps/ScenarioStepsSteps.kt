package metisloop.workflows.flows.scenariosteps.steps

import metisloop.workflow.flows.shared.NodeConext

class ScenarioStepsSteps(private val nodeConext: NodeConext) {
    fun startScenarioStep() = StartScenarioSteps()

    fun generateStep() = GenerateSteps(nodeConext)

    fun finishScenarioStep() = FinishScenarioSteps()
}
