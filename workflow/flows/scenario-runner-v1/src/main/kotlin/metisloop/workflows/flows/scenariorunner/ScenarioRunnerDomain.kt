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
            event.hasObjectivesProcessed() -> apply(aggregate, event.objectivesProcessed)
            event.hasStepsGenerated() -> apply(aggregate, event.stepsGenerated)
            event.hasStepExecuted() -> apply(aggregate, event.stepExecuted)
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
                    this.description = eventObj.description
                    this.validationTarget = eventObj.validationTarget
                    eventObj.stepsList.forEach { eventStep ->
                        this.steps.add(
                            ScenarioRunnerAggregateKt.step {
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
        this.currentStepIndex = 0
        this.runnerComplete = false
        this.passedObjectives = 0
        this.totalSteps = event.objectivesList.sumOf { it.stepsCount }
        this.passedSteps = 0

        // Initialize objective statuses
        event.objectivesList.forEachIndexed { index, objective ->
            this.objectiveStatuses.add(
                ScenarioRunnerAggregateKt.objectiveStatus {
                    this.objectiveIndex = index
                    this.objectiveDescription = objective.description
                    this.completed = false
                    this.passed = false
                    this.totalStepsForObjective = objective.stepsCount
                    // Initialize steps for this objective
                    objective.stepsList.forEachIndexed { stepIndex, step ->
                        this.steps.add(
                            ScenarioRunnerAggregateKt.stepResult {
                                this.stepIndex = stepIndex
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
        event: ScenarioRunnerEvent.ObjectivesProcessed,
    ): ScenarioRunnerAggregate = aggregate.copy { this.totalSteps = event.totalSteps }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.StepsGenerated,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            // Update the objective with generated steps
            val updatedObjectives =
                aggregate.objectivesList.mapIndexed { index, objective ->
                    if (index == event.objectiveIndex) {
                        objective.copy {
                            this.steps.clear()
                            event.generatedStepsList.forEach { eventStep ->
                                this.steps.add(
                                    ScenarioRunnerAggregateKt.step {
                                        this.name = eventStep.name
                                        this.description = eventStep.description
                                    }
                                )
                            }
                        }
                    } else {
                        objective
                    }
                }

            this.objectives.clear()
            this.objectives.addAll(updatedObjectives)

            // Update objective status with generated steps
            if (event.objectiveIndex < aggregate.objectiveStatusesCount) {
                val currentObjectiveStatus = aggregate.objectiveStatusesList[event.objectiveIndex]
                val updatedObjectiveStatus =
                    currentObjectiveStatus.copy {
                        this.totalStepsForObjective = event.generatedStepsList.size
                        this.steps.clear()
                        event.generatedStepsList.forEachIndexed { stepIndex, eventStep ->
                            this.steps.add(
                                ScenarioRunnerAggregateKt.stepResult {
                                    this.stepIndex = stepIndex
                                    this.stepName = eventStep.name
                                    this.stepDescription = eventStep.description
                                    this.executed = false
                                    this.passed = false
                                    this.resultMessage = ""
                                }
                            )
                        }
                    }
                this.objectiveStatuses[event.objectiveIndex] = updatedObjectiveStatus
            }

            // Update total steps count
            this.totalSteps = updatedObjectives.sumOf { it.stepsCount }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.StepExecuted,
    ): ScenarioRunnerAggregate =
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
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ObjectiveCompleted,
    ): ScenarioRunnerAggregate =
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
