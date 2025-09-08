package metisloop.workflows.flows.scenariorunner

import metisloop.shared.proto.ProtoEnvelope
import metisloop.shared.proto.ext.unpack
import metisloop.workflow.flows.shared.FlowDomain
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.domain.*

class ScenarioRunnerDomain :
    FlowDomain<ScenarioRunnerInput, ScenarioRunnerAggregate, ScenarioRunnerEvent> {

    override fun workflowName() = FlowName.SCENARIO_RUNNER_V1

    override fun unpackInput(envelope: ProtoEnvelope) =
        envelope.unpack(ScenarioRunnerInput.parser())

    override fun unpackAggregate(envelope: ProtoEnvelope) =
        envelope.unpack(ScenarioRunnerAggregate.parser())

    override fun unpackEvent(envelope: ProtoEnvelope) =
        envelope.unpack(ScenarioRunnerEvent.parser())

    override fun createEmptyAggregate(): ScenarioRunnerAggregate = scenarioRunnerAggregate {}

    override fun applyEvent(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent,
    ): ScenarioRunnerAggregate {
        return when {
            event.hasFlowStarted() -> apply(aggregate, event.flowStarted)
            event.hasObjectiveStarted() -> apply(aggregate, event.objectiveStarted)
            event.hasStepPrepared() -> apply(aggregate, event.stepPrepared)
            event.hasStepStarted() -> apply(aggregate, event.stepStarted)
            event.hasStepCompleted() -> apply(aggregate, event.stepCompleted)
            event.hasObjectiveCompleted() -> apply(aggregate, event.objectiveCompleted)
            event.hasFlowCompleted() -> apply(aggregate, event.flowCompleted)
            else -> aggregate
        }
    }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.FlowStarted,
    ): ScenarioRunnerAggregate = scenarioRunnerAggregate {
        event.objectivesList.forEach { eventObj ->
            this.objectives.add(
                ScenarioRunnerAggregateKt.scenarioObjective {
                    this.id = eventObj.id
                    this.description = eventObj.description
                    this.validationTarget = eventObj.validationTarget
                    eventObj.stepsList.forEach { eventStep ->
                        this.steps.add(
                            ScenarioRunnerAggregateKt.step {
                                this.id = eventStep.id
                                this.name = eventStep.name
                                this.description = eventStep.description
                            }
                        )
                    }
                }
            )
        }
        this.persona =
            ScenarioRunnerAggregateKt.runnerPersona {
                this.description = event.persona.description
                this.traits.addAll(event.persona.traitsList)
            }
        this.totalObjectives = event.objectivesCount
        this.currentObjectiveIndex = 0
        this.runnerComplete = false
        this.passedObjectives = 0
        this.totalSteps = event.objectivesList.sumOf { it.stepsCount }
        this.passedSteps = 0

        // Initialize objective statuses
        event.objectivesList.forEach { objective ->
            this.objectiveStatuses.add(
                ScenarioRunnerAggregateKt.objectiveStatus {
                    this.objectiveId = objective.id
                    this.objectiveDescription = objective.description
                    this.completed = false
                    this.passed = false
                    this.totalStepsForObjective = objective.stepsCount
                    // Initialize steps for this objective
                    objective.stepsList.forEach { step ->
                        this.steps.add(
                            ScenarioRunnerAggregateKt.stepResult {
                                this.stepId = step.id
                                this.stepName = step.name
                                this.stepDescription = step.description
                                this.executed = false
                                this.passed = false
                                this.resultMessage = ""
                            }
                        )
                    }
                }
            )
        }
    }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ObjectiveStarted,
    ): ScenarioRunnerAggregate = aggregate // No state changes needed for ObjectiveStarted

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.StepPrepared,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            // Add the single generated step to the objective
            val updatedObjectives =
                aggregate.objectivesList.map { objective ->
                    if (objective.id == event.objectiveId) {
                        objective.copy {
                            this.steps.add(
                                ScenarioRunnerAggregateKt.step {
                                    this.id = event.generatedStep.id
                                    this.name = event.generatedStep.name
                                    this.description = event.generatedStep.description
                                }
                            )
                        }
                    } else {
                        objective
                    }
                }

            this.objectives.clear()
            this.objectives.addAll(updatedObjectives)

            // Update objective status with the new step
            val updatedObjectiveStatuses =
                aggregate.objectiveStatusesList.map { objectiveStatus ->
                    if (objectiveStatus.objectiveId == event.objectiveId) {
                        val currentStepCount = objectiveStatus.stepsCount
                        objectiveStatus.copy {
                            this.totalStepsForObjective = currentStepCount + 1
                            this.steps.add(
                                ScenarioRunnerAggregateKt.stepResult {
                                    this.stepId = event.generatedStep.id
                                    this.stepName = event.generatedStep.name
                                    this.stepDescription = event.generatedStep.description
                                    this.executed = false
                                    this.passed = false
                                    this.resultMessage = ""
                                }
                            )
                        }
                    } else {
                        objectiveStatus
                    }
                }

            this.objectiveStatuses.clear()
            this.objectiveStatuses.addAll(updatedObjectiveStatuses)

            // Update total steps count
            this.totalSteps = updatedObjectives.sumOf { it.stepsCount }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.StepStarted,
    ): ScenarioRunnerAggregate = aggregate // No state changes needed for StepStarted

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.StepCompleted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            val updatedObjectiveStatuses =
                aggregate.objectiveStatusesList.map { objectiveStatus ->
                    if (objectiveStatus.objectiveId == event.objectiveId) {
                        val updatedSteps =
                            objectiveStatus.stepsList.map { step ->
                                if (step.stepId == event.stepId) {
                                    step.copy {
                                        this.executed = true
                                        this.passed = event.passed
                                        this.resultMessage = event.resultMessage
                                    }
                                } else {
                                    step
                                }
                            }

                        objectiveStatus.copy {
                            this.steps.clear()
                            this.steps.addAll(updatedSteps)
                        }
                    } else {
                        objectiveStatus
                    }
                }

            this.objectiveStatuses.clear()
            this.objectiveStatuses.addAll(updatedObjectiveStatuses)

            if (event.passed) {
                this.passedSteps++
            }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ObjectiveCompleted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            val updatedObjectiveStatuses =
                aggregate.objectiveStatusesList.map { objectiveStatus ->
                    if (objectiveStatus.objectiveId == event.objectiveId) {
                        objectiveStatus.copy {
                            this.completed = true
                            this.passed = event.overallPassed
                        }
                    } else {
                        objectiveStatus
                    }
                }

            this.objectiveStatuses.clear()
            this.objectiveStatuses.addAll(updatedObjectiveStatuses)

            // Find the current objective index to increment it
            val currentObjectiveIndex =
                aggregate.objectivesList.indexOfFirst { it.id == event.objectiveId }
            this.currentObjectiveIndex = currentObjectiveIndex + 1

            if (event.overallPassed) {
                this.passedObjectives++
            }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.FlowCompleted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            this.runnerComplete = true
            this.totalObjectives = event.totalObjectives
            this.passedObjectives = event.passedObjectives
            this.totalSteps = event.totalSteps
            this.passedSteps = event.passedSteps
        }
}
