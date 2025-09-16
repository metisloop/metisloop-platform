package metisloop.workflows.flows.objectivesteps

import metisloop.shared.proto.ProtoEnvelope
import metisloop.shared.proto.ext.unpack
import metisloop.workflow.flows.shared.FlowDomain
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.objectivesteps.v1.*

class ObjectiveStepsDomain :
    FlowDomain<ObjectiveStepsInput, ObjectiveStepsAggregate, ObjectiveStepsEvent> {

    override fun workflowName() = FlowName.OBJECTIVE_STEPS_V1

    override fun unpackInput(envelope: ProtoEnvelope) =
        envelope.unpack(ObjectiveStepsInput.parser())

    override fun unpackAggregate(envelope: ProtoEnvelope) =
        envelope.unpack(ObjectiveStepsAggregate.parser())

    override fun unpackEvent(envelope: ProtoEnvelope) =
        envelope.unpack(ObjectiveStepsEvent.parser())

    override fun createEmptyAggregate(): ObjectiveStepsAggregate = objectiveStepsAggregate {}

    override fun applyEvent(
        aggregate: ObjectiveStepsAggregate,
        event: ObjectiveStepsEvent,
    ): ObjectiveStepsAggregate {
        return when {
            event.hasFlowStarted() -> apply(aggregate, event.flowStarted)
            event.hasStepsGenerated() -> apply(aggregate, event.stepsGenerated)
            event.hasFlowCompleted() -> apply(aggregate, event.flowCompleted)
            else -> aggregate
        }
    }

    private fun apply(
        aggregate: ObjectiveStepsAggregate,
        event: ObjectiveStepsEvent.FlowStarted,
    ): ObjectiveStepsAggregate = objectiveStepsAggregate {
        this.objectiveGoal = event.objectiveGoal
        this.validationTarget = event.validationTarget
        this.persona =
            ObjectiveStepsAggregateKt.persona {
                this.description = event.persona.description
                this.traits.addAll(event.persona.traitsList)
            }
        this.completed = false
    }

    private fun apply(
        aggregate: ObjectiveStepsAggregate,
        event: ObjectiveStepsEvent.StepsGenerated,
    ): ObjectiveStepsAggregate =
        aggregate.copy {
            this.generatedSteps.clear()
            event.stepsList.forEach { eventStep ->
                this.generatedSteps.add(
                    ObjectiveStepsAggregateKt.step {
                        this.name = eventStep.name
                        this.description = eventStep.description
                    }
                )
            }
        }

    private fun apply(
        aggregate: ObjectiveStepsAggregate,
        event: ObjectiveStepsEvent.FlowCompleted,
    ): ObjectiveStepsAggregate =
        aggregate.copy {
            this.completed = true
            this.generatedSteps.clear()
            event.stepsList.forEach { eventStep ->
                this.generatedSteps.add(
                    ObjectiveStepsAggregateKt.step {
                        this.name = eventStep.name
                        this.description = eventStep.description
                    }
                )
            }
        }
}
