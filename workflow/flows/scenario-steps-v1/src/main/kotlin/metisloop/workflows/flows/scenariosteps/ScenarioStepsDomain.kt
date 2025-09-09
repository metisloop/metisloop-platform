package metisloop.workflows.flows.scenariosteps

import metisloop.shared.proto.ProtoEnvelope
import metisloop.shared.proto.ext.unpack
import metisloop.workflow.flows.shared.lib.FlowDomain
import metisloop.workflow.flows.shared.lib.FlowName
import metisloop.workflows.flows.scenariosteps.domain.*

class ScenarioStepsDomain :
    FlowDomain<ScenarioStepsInput, ScenarioStepsAggregate, ScenarioStepsEvent> {

    override fun workflowName() = FlowName.SCENARIO_STEPS_V1

    override fun unpackInput(envelope: ProtoEnvelope) = envelope.unpack(ScenarioStepsInput.parser())

    override fun unpackAggregate(envelope: ProtoEnvelope) =
        envelope.unpack(ScenarioStepsAggregate.parser())

    override fun unpackEvent(envelope: ProtoEnvelope) = envelope.unpack(ScenarioStepsEvent.parser())

    override fun createEmptyAggregate(): ScenarioStepsAggregate = scenarioStepsAggregate {}

    override fun applyEvent(
        aggregate: ScenarioStepsAggregate,
        event: ScenarioStepsEvent,
    ): ScenarioStepsAggregate {
        return when {
            event.hasFlowStarted() -> apply(aggregate, event.flowStarted)
            event.hasStepsGenerated() -> apply(aggregate, event.stepsGenerated)
            event.hasFlowCompleted() -> apply(aggregate, event.flowCompleted)
            else -> aggregate
        }
    }

    private fun apply(
        aggregate: ScenarioStepsAggregate,
        event: ScenarioStepsEvent.FlowStarted,
    ): ScenarioStepsAggregate = scenarioStepsAggregate {
        this.requestId = event.requestId
        this.objectiveDescription = event.objectiveDescription
        this.validationTarget = event.validationTarget
        this.persona =
            ScenarioStepsAggregateKt.persona {
                this.description = event.persona.description
                this.traits.addAll(event.persona.traitsList)
            }
        this.completed = false
    }

    private fun apply(
        aggregate: ScenarioStepsAggregate,
        event: ScenarioStepsEvent.StepsGenerated,
    ): ScenarioStepsAggregate =
        aggregate.copy {
            this.generatedSteps.clear()
            event.stepsList.forEach { eventStep ->
                this.generatedSteps.add(
                    ScenarioStepsAggregateKt.step {
                        this.name = eventStep.name
                        this.description = eventStep.description
                    }
                )
            }
        }

    private fun apply(
        aggregate: ScenarioStepsAggregate,
        event: ScenarioStepsEvent.FlowCompleted,
    ): ScenarioStepsAggregate =
        aggregate.copy {
            this.completed = true
            this.generatedSteps.clear()
            event.stepsList.forEach { eventStep ->
                this.generatedSteps.add(
                    ScenarioStepsAggregateKt.step {
                        this.name = eventStep.name
                        this.description = eventStep.description
                    }
                )
            }
        }
}
