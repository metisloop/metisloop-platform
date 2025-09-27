package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.AgentEvent
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepStarted

class ProcessCurrentObjective(private val objectiveRunner: ObjectiveRunner) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        if (!objectiveRunner.isRunning()) {
            logError("Objective Runner is not running")
            return emptyList()
        }

        val event =
            objectiveRunner.nextEvent()
                ?: run {
                    logError("Received null event")
                    return emptyList()
                }

        return handleAgentEvent(event, aggregate)
    }

    private fun handleAgentEvent(
        event: AgentEvent,
        aggregate: ScenarioRunnerAggregate,
    ): List<ScenarioRunnerEvent> =
        when {
            event.hasRunStepStarted() -> handleStepStarted(event, aggregate)
            event.hasRunStepCompleted() -> handleStepCompleted(event, aggregate)
            event.hasRunCompleted() -> handleRunCompleted(event, aggregate)
            event.hasRunFailed() -> handleRunFailed(event)
            else -> {
                logWarn("Unknown agent event type received")
                emptyList()
            }
        }

    private fun handleStepStarted(
        event: AgentEvent,
        aggregate: ScenarioRunnerAggregate,
    ): List<ScenarioRunnerEvent> {
        val obj = aggregate.getCurrentObjective()
        val stepNumber = aggregate.progressState.currentStepIndex + 1

        logInfo("Agent step started for objective: ${obj?.goal}")

        return listOf(
            scenarioRunnerEvent {
                stepStarted = objectiveStepStarted {
                    objectiveId = obj?.id.orEmpty()
                    this.stepNumber = stepNumber
                }
            }
        )
    }

    private fun handleStepCompleted(
        event: AgentEvent,
        aggregate: ScenarioRunnerAggregate,
    ): List<ScenarioRunnerEvent> {
        val step = event.runStepCompleted
        val obj = aggregate.getCurrentObjective()
        val stepNumber = aggregate.progressState.currentStepIndex + 1

        logInfo("Agent step completed: ${step.thinking}")

        return listOf(
            scenarioRunnerEvent {
                stepCompleted = objectiveStepCompleted {
                    objectiveId = obj?.id.orEmpty()
                    this.stepNumber = stepNumber
                    successful = true

                    if (step.hasUrlVisited()) urlVisited = step.urlVisited
                    if (step.hasScreenshotUrl()) screenshotUrl = step.screenshotUrl
                    if (step.hasThinking()) thinking = step.thinking
                    if (step.hasPreviousGoalEvaluation())
                        previousGoalEvaluation = step.previousGoalEvaluation
                    if (step.hasMemoryUpdate()) memoryUpdate = step.memoryUpdate
                    if (step.hasNextGoal()) nextGoal = step.nextGoal
                }
            }
        )
    }

    private fun handleRunCompleted(
        event: AgentEvent,
        aggregate: ScenarioRunnerAggregate,
    ): List<ScenarioRunnerEvent> {
        logInfo("Agent run completed - Task completed: ${event.runCompleted.taskCompleted}")
        objectiveRunner.stopRun()

        val currentObj = aggregate.getCurrentObjective() ?: return emptyList()

        return listOf(
            scenarioRunnerEvent {
                objectiveCompleted = objectiveCompleted {
                    objectiveId = currentObj.id
                    objectiveGoal = currentObj.goal
                    objectiveAssertion = currentObj.assertion
                    overallPassed = true // TODO: determine actual pass/fail status
                    totalSteps = aggregate.progressState.currentStepIndex
                    passedSteps =
                        aggregate.progressState.currentStepIndex // TODO: track actual passed steps
                }
            }
        )
    }

    private fun handleRunFailed(event: AgentEvent): List<ScenarioRunnerEvent> {
        logError("Agent run failed: ${event.runFailed.status.errorMessage}")
        objectiveRunner.stopRun()
        return emptyList() // TODO: add error event later
    }
}
