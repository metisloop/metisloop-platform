package metisloop.workflows.flows.regressionsteps.commands

import metisloop.workflow.flows.shared.NodeContext

class RegressionStepsCommands(private val nodeContext: NodeContext) {
    fun startRegressionSteps() = StartRegressionSteps()

    fun generateSteps() = GenerateSteps(nodeContext)

    fun finishRegressionSteps() = FinishRegressionSteps()
}
