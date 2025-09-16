package metisloop.workflows.flows.objectivesteps

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.buildFlow
import metisloop.workflows.flows.objectivesteps.commands.ObjectiveStepsCommands
import metisloop.workflows.flows.objectivesteps.v1.*

class ObjectiveStepsBuilder(nodeContext: NodeContext) :
    FlowBuilder<ObjectiveStepsInput, ObjectiveStepsAggregate, ObjectiveStepsEvent> {

    private val commands = ObjectiveStepsCommands(nodeContext)

    override fun name() = FlowName.OBJECTIVE_STEPS_V1

    override fun build() =
        buildFlow()
            .start("start-flow") { commands.startObjectiveSteps() }
            .step("generate-steps") { commands.generateSteps() }
            .finish("finish-flow") { commands.finishObjectiveSteps() }
            .build()
}
