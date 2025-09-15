package metisloop.workflows.flows.scenariosteps

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.buildFlow
import metisloop.workflows.flows.scenariosteps.steps.ScenarioStepsSteps
import metisloop.workflows.flows.scenariosteps.v1.*

class ScenarioStepsBuilder(nodeContext: NodeContext) :
    FlowBuilder<ScenarioStepsInput, ScenarioStepsAggregate, ScenarioStepsEvent> {

    private val steps = ScenarioStepsSteps(nodeContext)

    override fun name() = FlowName.SCENARIO_STEPS_V1

    override fun build() =
        buildFlow()
            .start("start-flow") { steps.startScenarioStep() }
            .step("generate-steps") { steps.generateStep() }
            .finish("finish-flow") { steps.finishScenarioStep() }
            .build()
}
