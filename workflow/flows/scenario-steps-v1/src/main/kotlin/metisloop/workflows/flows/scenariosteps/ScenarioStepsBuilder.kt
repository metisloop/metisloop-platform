package metisloop.workflows.flows.scenariosteps

import metisloop.workflow.flows.shared.lib.FlowBuilder
import metisloop.workflow.flows.shared.lib.FlowName
import metisloop.workflow.flows.shared.lib.FlowServices
import metisloop.workflow.flows.shared.lib.buildFlow
import metisloop.workflows.flows.scenariosteps.domain.*
import metisloop.workflows.flows.scenariosteps.steps.ScenarioStepsSteps

class ScenarioStepsBuilder(flowServices: FlowServices) :
    FlowBuilder<ScenarioStepsInput, ScenarioStepsAggregate, ScenarioStepsEvent> {

    private val steps = ScenarioStepsSteps(flowServices)

    override fun name() = FlowName.SCENARIO_STEPS_V1

    override fun build() =
        buildFlow()
            .start("start-flow") { steps.startFlow }
            .step("generate-steps") { steps.generateSteps }
            .finish("finish-flow") { steps.finishFlow }
            .build()
}
