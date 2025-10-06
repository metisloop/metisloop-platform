package metisloop.workflows.flows.scenariorunner

import metisloop.shared.lib.ext.unpack
import metisloop.shared.proto.ProtoBytes
import metisloop.workflow.flows.shared.FlowDomain
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.v1.*

class ScenarioRunnerFlowDomain :
    FlowDomain<ScenarioRunnerInput, ScenarioRunnerAggregate, ScenarioRunnerEvent> {

    override fun workflowName() = FlowName.SCENARIO_RUNNER_V1

    override fun unpackInput(envelope: ProtoBytes) = envelope.unpack(ScenarioRunnerInput.parser())

    override fun unpackAggregate(envelope: ProtoBytes) =
        envelope.unpack(ScenarioRunnerAggregate.parser())

    override fun unpackEvent(envelope: ProtoBytes) = envelope.unpack(ScenarioRunnerEvent.parser())

    override fun createEmptyAggregate(): ScenarioRunnerAggregate = scenarioRunnerAggregate {}

    override fun applyEvent(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent,
    ): ScenarioRunnerAggregate {
        return when {
            event.hasScenarioStarted() -> apply(aggregate, event.scenarioStarted)
            event.hasPersonaScenarioThought() -> aggregate // No state change needed
            event.hasPersonaObjectiveThought() -> aggregate // No state change needed
            event.hasPersonaObjectiveStepThought() -> aggregate // No state change needed
            event.hasObjectiveStarted() -> apply(aggregate, event.objectiveStarted)
            event.hasStepStarted() -> apply(aggregate, event.stepStarted)
            event.hasStepCompleted() -> apply(aggregate, event.stepCompleted)
            event.hasObjectiveCompleted() -> apply(aggregate, event.objectiveCompleted)
            event.hasScenarioPassed() -> apply(aggregate, event.scenarioPassed)
            event.hasScenarioFailed() -> apply(aggregate, event.scenarioFailed)
            else -> aggregate
        }
    }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ScenarioStarted,
    ): ScenarioRunnerAggregate = scenarioRunnerAggregate {
        this.inputs =
            ScenarioRunnerAggregateKt.scenarioInputs {
                event.objectivesList.forEach { eventObj ->
                    this.objectives.add(
                        ScenarioRunnerAggregateKt.ScenarioInputsKt.objective {
                            this.id = eventObj.id
                            this.goal = eventObj.goal
                            this.assertion = eventObj.assertion
                        }
                    )
                }
                this.persona =
                    ScenarioRunnerAggregateKt.ScenarioInputsKt.persona {
                        this.personaPrompt = event.persona.personaPrompt
                    }
                this.initialUrl = event.initialUrl
                this.name = event.name
                this.description = event.description
            }
        this.progressState =
            ScenarioRunnerAggregateKt.progressState {
                this.currentObjectiveIndex = 0
                this.runnerComplete = false
                this.currentStepIndex = 0
                this.agentRunning = false
                this.browserSessionId = event.sessionId
            }
    }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ObjectiveStarted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            // Create new ObjectiveState when objective starts
            this.objectiveStates.add(
                ScenarioRunnerAggregateKt.objectiveState {
                    this.objectiveId = event.objectiveId
                    this.objectiveGoal = event.objectiveGoal
                    this.objectiveAssertion = event.objectiveAssertion
                    this.completed = false
                    this.passed = false
                    this.totalStepsForObjective = 0
                }
            )
            // Set agent running to true when objective starts
            this.progressState =
                aggregate.progressState.copy {
                    this.agentRunning = true
                    this.objectiveStepRunning = false
                }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ObjectiveStepStarted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            // Set objective step running to true
            this.progressState = aggregate.progressState.copy { this.objectiveStepRunning = true }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ObjectiveStepCompleted,
    ): ScenarioRunnerAggregate {
        val currentObjectiveIndex = aggregate.progressState.currentObjectiveIndex

        return aggregate.copy {
            // Find the current objective state and append the step
            if (currentObjectiveIndex < aggregate.objectiveStatesCount) {
                // Clear and rebuild the objective states list
                this.objectiveStates.clear()
                aggregate.objectiveStatesList.forEachIndexed { index, state ->
                    if (index == currentObjectiveIndex) {
                        // Add updated state with new step
                        this.objectiveStates.add(
                            state
                                .toBuilder()
                                .addSteps(
                                    ScenarioRunnerAggregateKt.objectiveStepState {
                                        this.stepNumber = event.stepNumber
                                        this.successful = event.successful
                                        if (event.hasUrlVisited())
                                            this.urlVisited = event.urlVisited
                                        if (event.hasScreenshotUrl())
                                            this.screenshotUrl = event.screenshotUrl
                                        if (event.hasThinking()) this.thinking = event.thinking
                                        if (event.hasPreviousGoalEvaluation())
                                            this.previousGoalEvaluation =
                                                event.previousGoalEvaluation
                                        if (event.hasMemoryUpdate())
                                            this.memoryUpdate = event.memoryUpdate
                                        if (event.hasNextGoal()) this.nextGoal = event.nextGoal
                                    }
                                )
                                .build()
                        )
                    } else {
                        // Keep existing state
                        this.objectiveStates.add(state)
                    }
                }
            }

            // Update progress state to move to next step and mark step as not running
            this.progressState =
                aggregate.progressState.copy {
                    this.currentStepIndex = aggregate.progressState.currentStepIndex + 1
                    this.objectiveStepRunning = false
                }
        }
    }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ObjectiveCompleted,
    ): ScenarioRunnerAggregate {
        val currentObjectiveIndex = aggregate.progressState.currentObjectiveIndex

        return aggregate.copy {
            // Update the existing objective state with completion data
            if (currentObjectiveIndex < aggregate.objectiveStatesCount) {
                // Clear and rebuild the objective states list
                this.objectiveStates.clear()
                aggregate.objectiveStatesList.forEachIndexed { index, state ->
                    if (index == currentObjectiveIndex) {
                        // Add updated state with completion data
                        this.objectiveStates.add(
                            state
                                .toBuilder()
                                .setCompleted(true)
                                .setPassed(event.overallPassed)
                                .setTotalStepsForObjective(event.totalSteps)
                                .build()
                        )
                    } else {
                        // Keep existing state
                        this.objectiveStates.add(state)
                    }
                }
            }

            // Update progress state to move to next objective and reset step index
            this.progressState =
                aggregate.progressState.copy {
                    this.currentObjectiveIndex = aggregate.progressState.currentObjectiveIndex + 1
                    this.currentStepIndex = 0
                    this.agentRunning = false
                    this.objectiveStepRunning = false
                }
        }
    }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ScenarioPassed,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            this.progressState = aggregate.progressState.copy { this.runnerComplete = true }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ScenarioFailed,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            this.progressState =
                aggregate.progressState.copy {
                    this.runnerComplete = true
                    this.agentRunning = false
                }
        }
}
