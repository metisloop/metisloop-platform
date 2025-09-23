package metisloop.workflows.flows.scenariorunner.domain

import metisloop.shared.lib.ext.unpack
import metisloop.shared.proto.ProtoBytes
import metisloop.workflow.flows.shared.FlowDomain
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.v1.*

class ScenarioRunnerDomain :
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
            event.hasExploratoryScenarioStarted() ->
                apply(aggregate, event.exploratoryScenarioStarted)
            event.hasObjectiveStarted() -> apply(aggregate, event.objectiveStarted)
            event.hasStepStarted() -> apply(aggregate, event.stepStarted)
            event.hasStepCompleted() -> apply(aggregate, event.stepCompleted)
            event.hasObjectiveCompleted() -> apply(aggregate, event.objectiveCompleted)
            event.hasBrowserAgentStarted() -> apply(aggregate, event.browserAgentStarted)
            event.hasBrowserAgentRunStarted() -> apply(aggregate, event.browserAgentRunStarted)
            event.hasBrowserAgentRunCompleted() -> apply(aggregate, event.browserAgentRunCompleted)
            event.hasBrowserAgentStopped() -> apply(aggregate, event.browserAgentStopped)
            event.hasScenarioCompleted() -> apply(aggregate, event.scenarioCompleted)
            event.hasScenarioFailed() -> apply(aggregate, event.scenarioFailed)
            else -> aggregate
        }
    }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ExploratoryScenarioStarted,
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
                        this.description = event.persona.description
                        this.traits.addAll(event.persona.traitsList)
                    }
                this.initialUrl = event.initialUrl
            }
        this.progressState =
            ScenarioRunnerAggregateKt.progressState {
                this.currentObjectiveIndex = 0
                this.runnerComplete = false
                this.currentStepIndex = 0
                this.agentRunning = false
            }
    }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ObjectiveStarted,
    ): ScenarioRunnerAggregate = aggregate // No state changes needed for ObjectiveStarted

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ObjectiveStepStarted,
    ): ScenarioRunnerAggregate = aggregate // No state changes needed for ObjectiveStepStarted

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ObjectiveStepCompleted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            // Update progress state to move to next step
            this.progressState =
                aggregate.progressState.copy {
                    this.currentStepIndex = aggregate.progressState.currentStepIndex + 1
                }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ObjectiveCompleted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            // Store the completed objective result
            this.lastObjectiveResult =
                ScenarioRunnerAggregateKt.objectiveResult {
                    this.objectiveId = event.objectiveId
                    this.objectiveGoal = event.objectiveGoal
                    this.objectiveAssertion = event.objectiveAssertion
                    this.completed = true
                    this.passed = event.overallPassed
                    this.totalStepsForObjective = event.totalSteps
                    // Steps will be populated by the command that generates this event
                }

            // Update progress state to move to next objective and reset step index
            this.progressState =
                aggregate.progressState.copy {
                    this.currentObjectiveIndex = aggregate.progressState.currentObjectiveIndex + 1
                    this.currentStepIndex = 0
                    this.agentRunning = false
                }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ScenarioCompleted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            this.progressState = aggregate.progressState.copy { this.runnerComplete = true }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.BrowserAgentStarted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            this.progressState =
                aggregate.progressState.copy { this.browserSessionId = event.sessionId }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.BrowserAgentStopped,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            this.progressState = aggregate.progressState.copy { this.browserSessionId = "" }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.BrowserAgentRunCompleted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            // Update progress state with browser execution results
            this.progressState =
                aggregate.progressState.copy {
                    this.lastBrowserRunId = event.runId
                    this.lastTaskCompleted = event.taskCompleted
                }

            // Store browser execution results
            this.lastBrowserAgentResult =
                ScenarioRunnerAggregateKt.browserAgentResult {
                    this.browserStepHistory.addAll(
                        event.browserHistoryList.map { step ->
                            ScenarioRunnerAggregateKt.BrowserAgentResultKt.browserAgentStep {
                                this.urlVisited = step.urlVisited
                                this.thought = step.thought
                                this.memory = step.memory
                                this.action = step.action
                                if (step.hasScreenshotUrl()) {
                                    this.screenshotUrl = step.screenshotUrl
                                }
                            }
                        }
                    )
                    if (event.hasGifUrl()) {
                        this.lastGifUrl = event.gifUrl
                    }
                }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.BrowserAgentRunStarted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            this.progressState = aggregate.progressState.copy { this.agentRunning = true }
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.BrowserAgentRunCompleted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            this.progressState = aggregate.progressState.copy { this.agentRunning = false }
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
