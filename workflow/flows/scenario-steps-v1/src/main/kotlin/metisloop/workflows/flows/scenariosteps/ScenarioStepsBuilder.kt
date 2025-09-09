package metisloop.workflows.flows.scenariosteps

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.FlowServices
import metisloop.workflow.flows.shared.buildFlow
import metisloop.workflows.flows.scenariosteps.steps.ScenarioStepsSteps
import metisloop.workflows.flows.scenariosteps.v1.*

class ScenarioStepsBuilder(flowServices: FlowServices) :
    FlowBuilder<ScenarioStepsInput, ScenarioStepsAggregate, ScenarioStepsEvent> {

    private val steps = ScenarioStepsSteps(flowServices)

    override fun name() = FlowName.SCENARIO_STEPS_V1

    override fun build() =
        buildFlow()
            .start("start-flow") { steps.startScenarioSteps }
            .step("generate-steps") { steps.generateSteps }
            .finish("finish-flow") { steps.finishScenarioSteps }
            .build()
}
