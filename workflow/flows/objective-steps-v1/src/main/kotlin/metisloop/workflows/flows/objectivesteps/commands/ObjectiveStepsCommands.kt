package metisloop.workflows.flows.objectivesteps.commands

import metisloop.workflow.flows.shared.NodeContext

class ObjectiveStepsCommands(private val nodeContext: NodeContext) {
    fun startObjectiveSteps() = StartObjectiveSteps()

    fun generateSteps() = GenerateSteps(nodeContext)

    fun finishObjectiveSteps() = FinishObjectiveSteps()
}
