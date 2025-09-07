package metisloop.workflows.flows.scenariosimulation

import com.google.protobuf.kotlin.unpack
import metisloop.shared.proto.ProtoEnvelope
import metisloop.shared.proto.ext.unpack
import metisloop.workflow.flows.shared.FlowConst
import metisloop.workflow.flows.shared.FlowDomain
import metisloop.workflows.flows.scenariosimulation.domain.*

class ScenarioSimulationDomain :
    FlowDomain<ScenarioSimulationInput, ScenarioSimulationAggregate, ScenarioSimulationEvent> {

    override fun workflowName() = FlowConst.FlowName.SCENARIO_SIMULATION_V1

    override fun unpackInput(envelope: ProtoEnvelope) =
        envelope.unpack(ScenarioSimulationInput.parser())

    override fun unpackAggregate(envelope: ProtoEnvelope) =
        envelope.unpack(ScenarioSimulationAggregate.parser())

    override fun unpackEvent(envelope: ProtoEnvelope) =
        envelope.unpack(ScenarioSimulationEvent.parser())

    override fun createEmptyAggregate(): ScenarioSimulationAggregate =
        scenarioSimulationAggregate {}

    override fun applyEvent(
        aggregate: ScenarioSimulationAggregate,
        event: ScenarioSimulationEvent,
    ): ScenarioSimulationAggregate {
        return when {
            event.hasFlowStarted() -> apply(aggregate, event.flowStarted)
            event.hasObjectivesProcessed() -> apply(aggregate, event.objectivesProcessed)
            event.hasStepGenerated() -> apply(aggregate, event.stepGenerated)
            event.hasStepExecuted() -> apply(aggregate, event.stepExecuted)
            event.hasObjectiveCompleted() -> apply(aggregate, event.objectiveCompleted)
            event.hasFlowCompleted() -> apply(aggregate, event.flowCompleted)
            else -> aggregate
        }
    }

    private fun apply(
        aggregate: ScenarioSimulationAggregate,
        event: ScenarioSimulationEvent.FlowStarted,
    ): ScenarioSimulationAggregate = scenarioSimulationAggregate {
        event.objectivesList.forEach { eventObj ->
            this.objectives.add(
                ScenarioSimulationAggregateKt.scenarioObjective {
                    this.description = eventObj.description
                    this.validationTarget = eventObj.validationTarget
                }
            )
        }
        this.persona =
            ScenarioSimulationAggregateKt.simulationPersona {
                this.description = event.persona.description
                this.traits.addAll(event.persona.traitsList)
            }
        this.totalObjectives = event.objectivesCount
        this.currentObjectiveIndex = 0
        this.currentStepIndex = 0
        this.simulationComplete = false
        this.passedObjectives = 0
        this.totalSteps = 0
        this.passedSteps = 0

        // Initialize objective statuses
        event.objectivesList.forEachIndexed { index, objective ->
            this.objectiveStatuses.add(
                ScenarioSimulationAggregateKt.objectiveStatus {
                    this.objectiveIndex = index
                    this.objectiveDescription = objective.description
                    this.completed = false
                    this.passed = false
                    this.totalStepsForObjective = 0
                }
            )
        }
    }

    private fun apply(
        aggregate: ScenarioSimulationAggregate,
        event: ScenarioSimulationEvent.ObjectivesProcessed,
    ): ScenarioSimulationAggregate = aggregate.copy { this.totalSteps = event.totalSteps }

    private fun apply(
        aggregate: ScenarioSimulationAggregate,
        event: ScenarioSimulationEvent.StepGenerated,
    ): ScenarioSimulationAggregate =
        aggregate.copy {
            val objectiveStatus =
                this.objectiveStatuses[event.objectiveIndex].copy {
                    this.totalStepsForObjective++
                    this.steps.add(
                        ScenarioSimulationAggregateKt.stepResult {
                            this.stepIndex = event.stepIndex
                            this.stepName = event.stepName
                            this.stepDescription = event.stepDescription
                            this.executed = false
                            this.passed = false
                            this.resultMessage = ""
                        }
                    )
                }
            this.objectiveStatuses[event.objectiveIndex] = objectiveStatus
        }

    private fun apply(
        aggregate: ScenarioSimulationAggregate,
        event: ScenarioSimulationEvent.StepExecuted,
    ): ScenarioSimulationAggregate =
        aggregate.copy {
            val objectiveStatus = this.objectiveStatuses[event.objectiveIndex]
            val updatedSteps =
                objectiveStatus.stepsList.mapIndexed { index, step ->
                    if (index == event.stepIndex) {
                        step.copy {
                            this.executed = true
                            this.passed = event.passed
                            this.resultMessage = event.resultMessage
                        }
                    } else {
                        step
                    }
                }

            val updatedObjectiveStatus =
                objectiveStatus.copy {
                    this.steps.clear()
                    this.steps.addAll(updatedSteps)
                }

            this.objectiveStatuses[event.objectiveIndex] = updatedObjectiveStatus
            this.currentStepIndex = event.stepIndex + 1

            if (event.passed) {
                this.passedSteps++
            }
        }

    private fun apply(
        aggregate: ScenarioSimulationAggregate,
        event: ScenarioSimulationEvent.ObjectiveCompleted,
    ): ScenarioSimulationAggregate =
        aggregate.copy {
            val objectiveStatus =
                this.objectiveStatuses[event.objectiveIndex].copy {
                    this.completed = true
                    this.passed = event.overallPassed
                }

            this.objectiveStatuses[event.objectiveIndex] = objectiveStatus
            this.currentObjectiveIndex = event.objectiveIndex + 1
            this.currentStepIndex = 0

            if (event.overallPassed) {
                this.passedObjectives++
            }
        }

    private fun apply(
        aggregate: ScenarioSimulationAggregate,
        event: ScenarioSimulationEvent.FlowCompleted,
    ): ScenarioSimulationAggregate =
        aggregate.copy {
            this.simulationComplete = true
            this.totalObjectives = event.totalObjectives
            this.passedObjectives = event.passedObjectives
            this.totalSteps = event.totalSteps
            this.passedSteps = event.passedSteps
        }
}
