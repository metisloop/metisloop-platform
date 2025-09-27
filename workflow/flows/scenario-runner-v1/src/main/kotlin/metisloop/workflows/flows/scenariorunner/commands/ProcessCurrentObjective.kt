package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.AgentEvent
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepStarted

class ProcessCurrentObjective(val browserAgentRunner: BrowserAgentRunner) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val isRunning = browserAgentRunner.isRunning()
        println("DEBUG: ProcessCurrentObjective - browserAgentRunner.isRunning()=$isRunning")

        if (!isRunning) {
            // Browser agent run has completed but no completion event to emit
            println("DEBUG: ProcessCurrentObjective - agent not running, returning empty")
            return emptyList()
        }

        val nextEvent = browserAgentRunner.nextEvent()
        println("DEBUG: ProcessCurrentObjective - nextEvent=$nextEvent")
        return if (nextEvent != null) {
            handleAgentEvent(nextEvent, aggregate)
        } else {
            // No events ready yet, return empty list and wait for next cycle
            println("DEBUG: ProcessCurrentObjective - no events ready, returning empty")
            emptyList()
        }
    }

    private fun handleAgentEvent(
        event: AgentEvent,
        aggregate: ScenarioRunnerAggregate,
    ): List<ScenarioRunnerEvent> =
        when {
            event.hasRunStepStarted() -> {
                val step = event.runStepStarted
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
                // Stop the browser agent runner
                browserAgentRunner.stopRun()

                // Immediately emit objective completed event
                val currentObj = aggregate.getCurrentObjective()
                println(
                    "DEBUG: ProcessCurrentObjective - emitting ObjectiveCompleted for ${currentObj?.id}"
                )
                if (currentObj != null) {
                    listOf(
                        scenarioRunnerEvent {
                            objectiveCompleted = objectiveCompleted {
                                objectiveId = currentObj.id
                                objectiveGoal = currentObj.goal
                                objectiveAssertion = currentObj.assertion
                                overallPassed = true // TODO: determine actual pass/fail status
                                totalSteps = aggregate.progressState.currentStepIndex
                                passedSteps =
                                    aggregate.progressState
                                        .currentStepIndex // TODO: track actual passed steps
                            }
                        }
                    )
                } else {
                    emptyList()
                }
            }

            event.hasRunFailed() -> {
                logError("Agent run failed: ${event.runFailed.status.errorMessage}")
                // Stop the browser agent runner
                browserAgentRunner.stopRun()
                emptyList() // TODO: add error event later
            }

            else -> {
                logWarn("Unknown agent event type received")
                emptyList()
            }
        }
}
