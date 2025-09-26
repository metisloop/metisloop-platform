package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.AgentEvent
import metisloop.services.browseragent.api.client.getTypedResult
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepStarted

class StepBrowserAgentRun(val browserAgentRunner: ObjectiveRunner) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        if (!browserAgentRunner.isRunning()) {
            // If the browser agent is not running but the objective is still marked as running,
            // we need to complete the objective to prevent infinite loop
            if (aggregate.progressState.objectiveRunning) {
                logWarn("Browser agent stopped but objective still running - completing objective")
                val obj = aggregate.getCurrentObjective()

                return listOf(
                    scenarioRunnerEvent {
                        this.objectiveCompleted = objectiveCompleted {
                            objectiveId = obj?.id.orEmpty()
                            objectiveGoal = obj?.goal.orEmpty()
                            objectiveAssertion = obj?.assertion.orEmpty()
                            overallPassed = false // Mark as failed since agent stopped unexpectedly
                            totalSteps = aggregate.progressState.currentStepIndex
                            passedSteps = 0
                        }
                    }
                )
            }
            return emptyList()
        }

        val nextEvent = browserAgentRunner.nextEvent()
        return handleAgentEvent(nextEvent, aggregate)
    }

    private fun handleAgentEvent(
        event: AgentEvent,
        aggregate: ScenarioRunnerAggregate,
    ): List<ScenarioRunnerEvent> =
        when {
            event.hasRunStepStarted() -> {
                val stepNumber = aggregate.progressState.currentStepIndex + 1
                val obj = aggregate.getCurrentObjective()

                logInfo("Agent step started for objective: ${obj?.goal}")

                listOf(
                    scenarioRunnerEvent {
                        stepStarted = objectiveStepStarted {
                            objectiveId = obj?.id.orEmpty()
                            this.stepNumber = stepNumber
                        }
                    }
                )
            }

            event.hasRunStepCompleted() -> {
                val step = event.runStepCompleted
                val stepNumber = aggregate.progressState.currentStepIndex + 1
                val obj = aggregate.getCurrentObjective()

                logInfo("Agent step completed: ${step.thinking}")

                listOf(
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

            event.hasRunCompleted() -> {
                logInfo("Agent run completed - Task completed: ${event.runCompleted.taskCompleted}")

                val objectivePassed =
                    event.runCompleted.getTypedResult<ObjectiveRunner.ObjectiveResult>()

                val obj = aggregate.getCurrentObjective()

                listOf(
                    scenarioRunnerEvent {
                        this.objectiveCompleted = objectiveCompleted {
                            objectiveId = obj?.id.orEmpty()
                            objectiveGoal = obj?.goal.orEmpty()
                            objectiveAssertion = obj?.assertion.orEmpty()
                            overallPassed = objectivePassed?.completed ?: false
                            totalSteps = aggregate.progressState.currentStepIndex
                            passedSteps = aggregate.progressState.currentStepIndex // For now, assume all steps passed
                        }
                    }
                )
            }

            event.hasRunFailed() -> {
                logError("Agent run failed: ${event.runFailed.status.errorMessage}")

                val obj = aggregate.getCurrentObjective()

                listOf(
                    scenarioRunnerEvent {
                        this.objectiveCompleted = objectiveCompleted {
                            objectiveId = obj?.id.orEmpty()
                            objectiveGoal = obj?.goal.orEmpty()
                            objectiveAssertion = obj?.assertion.orEmpty()
                            overallPassed = false // Failed
                            totalSteps = aggregate.progressState.currentStepIndex
                            passedSteps = 0 // None passed since it failed
                        }
                    }
                )
            }

            else -> {
                logWarn("Unknown agent event type received")
                emptyList()
            }
        }
}
