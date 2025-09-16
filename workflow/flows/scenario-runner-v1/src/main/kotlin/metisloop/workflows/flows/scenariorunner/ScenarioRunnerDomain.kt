package metisloop.workflows.flows.scenariorunner

import metisloop.shared.proto.ProtoEnvelope
import metisloop.shared.proto.ext.unpack
import metisloop.workflow.flows.shared.FlowDomain
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.v1.*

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
            event.hasRegressionScenarioStarted() ->
                apply(aggregate, event.regressionScenarioStarted)
            event.hasExploratoryScenarioStarted() ->
                apply(aggregate, event.exploratoryScenarioStarted)
            event.hasObjectiveStarted() -> apply(aggregate, event.objectiveStarted)
            event.hasStepPrepared() -> apply(aggregate, event.stepPrepared)
            event.hasStepStarted() -> apply(aggregate, event.stepStarted)
            event.hasStepCompleted() -> apply(aggregate, event.stepCompleted)
            event.hasObjectiveCompleted() -> apply(aggregate, event.objectiveCompleted)
            event.hasBrowserAgentStarted() -> apply(aggregate, event.browserAgentStarted)
            event.hasBrowserAgentStopped() -> apply(aggregate, event.browserAgentStopped)
            event.hasBrowserAgentRunCompleted() -> apply(aggregate, event.browserAgentRunCompleted)
            event.hasScenarioCompleted() -> apply(aggregate, event.scenarioCompleted)
            else -> aggregate
        }
    }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.RegressionScenarioStarted,
    ): ScenarioRunnerAggregate = scenarioRunnerAggregate {
        // Set scenario type
        this.scenarioType = ScenarioType.REGRESSION

        event.objectivesList.forEach { eventObj ->
            this.objectives.add(
                ScenarioRunnerAggregateKt.scenarioObjective {
                    this.id = eventObj.id
                    this.goal = eventObj.goal
                    this.assertion = eventObj.assertion
                    // No steps added here - they will come from StepPrepared events
                }
            )

            // Store original steps for PublishRegressionSteps to access
            if (eventObj.stepsCount > 0) {
                this.originalRegressionObjectives.add(
                    ScenarioRunnerAggregateKt.regressionObjectiveWithSteps {
                        this.objectiveId = eventObj.id
                        eventObj.stepsList.forEach { step ->
                            this.originalSteps.add(
                                ScenarioRunnerAggregateKt.step {
                                    this.id = step.id
                                    this.name = step.name
                                    this.description = step.description
                                    this.stepNumber = step.stepNumber
                                }
                            )
                        }
                    }
                )
            }
        }
        this.persona =
            ScenarioRunnerAggregateKt.runnerPersona {
                this.description = event.persona.description
                this.traits.addAll(event.persona.traitsList)
            }
        this.initialUrl = event.initialUrl
        this.totalObjectives = event.objectivesCount
        this.currentObjectiveIndex = 0
        this.runnerComplete = false
        this.passedObjectives = 0
        this.totalSteps = 0 // Will be updated as steps are prepared
        this.passedSteps = 0

        // Initialize objective statuses without steps
        event.objectivesList.forEach { objective ->
            this.objectiveStatuses.add(
                ScenarioRunnerAggregateKt.objectiveStatus {
                    this.objectiveId = objective.id
                    this.objectiveGoal = objective.goal
                    this.objectiveAssertion = objective.assertion
                    this.completed = false
                    this.passed = false
                    this.totalStepsForObjective = 0 // Will be updated as steps are prepared
                }
            )
        }
    }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.ExploratoryScenarioStarted,
    ): ScenarioRunnerAggregate = scenarioRunnerAggregate {
        // Set scenario type
        this.scenarioType = ScenarioType.EXPLORATORY

        event.objectivesList.forEach { eventObj ->
            this.objectives.add(
                ScenarioRunnerAggregateKt.scenarioObjective {
                    this.id = eventObj.id
                    this.goal = eventObj.goal
                    this.assertion = eventObj.assertion
                    // No steps added here - they will come from StepPrepared events
                }
            )
        }
        this.persona =
            ScenarioRunnerAggregateKt.runnerPersona {
                this.description = event.persona.description
                this.traits.addAll(event.persona.traitsList)
            }
        this.initialUrl = event.initialUrl
        this.totalObjectives = event.objectivesCount
        this.currentObjectiveIndex = 0
        this.runnerComplete = false
        this.passedObjectives = 0
        this.totalSteps = 0 // Will be updated as steps are prepared
        this.passedSteps = 0

        // Initialize objective statuses without steps
        event.objectivesList.forEach { objective ->
            this.objectiveStatuses.add(
                ScenarioRunnerAggregateKt.objectiveStatus {
                    this.objectiveId = objective.id
                    this.objectiveGoal = objective.goal
                    this.objectiveAssertion = objective.assertion
                    this.completed = false
                    this.passed = false
                    this.totalStepsForObjective = 0 // Will be updated as steps are prepared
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
                                    this.stepNumber = event.stepNumber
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
                                    this.stepNumber = event.stepNumber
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
                                        this.resultMessage = event.details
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
        event: ScenarioRunnerEvent.ScenarioCompleted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            this.runnerComplete = true
            this.totalObjectives = event.totalObjectives
            this.passedObjectives = event.passedObjectives
            this.totalSteps = event.totalSteps
            this.passedSteps = event.passedSteps
        }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.BrowserAgentStarted,
    ): ScenarioRunnerAggregate = aggregate.copy { this.browserSessionId = event.sessionId }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.BrowserAgentStopped,
    ): ScenarioRunnerAggregate = aggregate.copy { this.browserSessionId = "" }

    private fun apply(
        aggregate: ScenarioRunnerAggregate,
        event: ScenarioRunnerEvent.BrowserAgentRunCompleted,
    ): ScenarioRunnerAggregate =
        aggregate.copy {
            this.lastBrowserRunId = event.runId
            this.lastTaskCompleted = event.taskCompleted
            this.browserStepHistory.clear()
            this.browserStepHistory.addAll(
                event.browserHistoryList.map { step ->
                    ScenarioRunnerAggregateKt.browserStep {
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

            // Update the current step in the current objective with browser execution results
            val currentObjectiveIndex = aggregate.currentObjectiveIndex
            if (currentObjectiveIndex < aggregate.objectiveStatusesCount) {
                val updatedObjectiveStatuses =
                    aggregate.objectiveStatusesList.mapIndexed { index, objectiveStatus ->
                        if (index == currentObjectiveIndex) {
                            // Find the first unexecuted step and update it with browser results
                            var stepExecuted = false
                            val updatedSteps =
                                objectiveStatus.stepsList.map { step ->
                                    if (!step.executed && !stepExecuted) {
                                        // Mark this step as the one that was just executed by the
                                        // browser agent
                                        stepExecuted = true
                                        step.copy {
                                            this.executed = true
                                            this.passed = event.taskCompleted
                                            this.resultMessage = event.details

                                            // Add screenshot URLs from browser history
                                            this.screenshotUrls.clear()
                                            event.browserHistoryList.forEach { historyStep ->
                                                if (historyStep.hasScreenshotUrl()) {
                                                    this.screenshotUrls.add(
                                                        historyStep.screenshotUrl
                                                    )
                                                }
                                            }

                                            // Add GIF URL if available
                                            if (event.hasGifUrl()) {
                                                this.gifUrl = event.gifUrl
                                            }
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
            }
        }
}
