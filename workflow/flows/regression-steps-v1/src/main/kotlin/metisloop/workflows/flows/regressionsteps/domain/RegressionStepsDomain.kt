package metisloop.workflows.flows.regressionsteps.domain

import metisloop.shared.lib.ext.unpack
import metisloop.shared.proto.ProtoEnvelope
import metisloop.workflow.flows.shared.FlowDomain
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.regressionsteps.v1.*

class RegressionStepsDomain :
    FlowDomain<RegressionStepsInput, RegressionStepsAggregate, RegressionStepsEvent> {

    override fun workflowName() = FlowName.REGRESSION_STEPS_V1

    override fun unpackInput(envelope: ProtoEnvelope) =
        envelope.unpack(RegressionStepsInput.parser())

    override fun unpackAggregate(envelope: ProtoEnvelope) =
        envelope.unpack(RegressionStepsAggregate.parser())

    override fun unpackEvent(envelope: ProtoEnvelope) =
        envelope.unpack(RegressionStepsEvent.parser())

    override fun createEmptyAggregate(): RegressionStepsAggregate = regressionStepsAggregate {}

    override fun applyEvent(
        aggregate: RegressionStepsAggregate,
        event: RegressionStepsEvent,
    ): RegressionStepsAggregate {
        return when {
            event.hasFlowStarted() -> apply(aggregate, event.flowStarted)
            event.hasStepsGenerated() -> apply(aggregate, event.stepsGenerated)
            event.hasFlowCompleted() -> apply(aggregate, event.flowCompleted)
            else -> aggregate
        }
    }

    private fun apply(
        aggregate: RegressionStepsAggregate,
        event: RegressionStepsEvent.FlowStarted,
    ): RegressionStepsAggregate = regressionStepsAggregate {
        this.objectiveGoal = event.objectiveGoal
        this.objectiveAssertion = event.objectiveAssertion
        this.persona =
            RegressionStepsAggregateKt.persona {
                this.description = event.persona.description
                this.traits.addAll(event.persona.traitsList)
            }
        this.completed = false
    }

    private fun apply(
        aggregate: RegressionStepsAggregate,
        event: RegressionStepsEvent.StepsGenerated,
    ): RegressionStepsAggregate =
        aggregate.copy {
            this.generatedSteps.clear()
            event.stepsList.forEach { eventStep ->
                this.generatedSteps.add(
                    RegressionStepsAggregateKt.step {
                        this.name = eventStep.name
                        this.description = eventStep.description
                    }
                )
            }
        }

    private fun apply(
        aggregate: RegressionStepsAggregate,
        event: RegressionStepsEvent.FlowCompleted,
    ): RegressionStepsAggregate =
        aggregate.copy {
            this.completed = true
            this.generatedSteps.clear()
            event.stepsList.forEach { eventStep ->
                this.generatedSteps.add(
                    RegressionStepsAggregateKt.step {
                        this.name = eventStep.name
                        this.description = eventStep.description
                    }
                )
            }
        }
}
