package metisloop.workflows.flows.regressionsteps.domain

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.buildFlow
import metisloop.workflows.flows.regressionsteps.commands.RegressionStepsCommands
import metisloop.workflows.flows.regressionsteps.v1.*

class RegressionStepsBuilder(nodeContext: NodeContext) :
    FlowBuilder<RegressionStepsInput, RegressionStepsAggregate, RegressionStepsEvent> {

    private val commands = RegressionStepsCommands(nodeContext)

    override fun name() = FlowName.REGRESSION_STEPS_V1

    override fun build() =
        buildFlow()
            .start(nodeId = "start-flow") { commands.startRegressionSteps() }
            .step(nodeId = "generate-steps", retries = 3) { commands.generateSteps() }
            .finish(nodeId = "finish-flow") { commands.finishRegressionSteps() }
            .build()
}
