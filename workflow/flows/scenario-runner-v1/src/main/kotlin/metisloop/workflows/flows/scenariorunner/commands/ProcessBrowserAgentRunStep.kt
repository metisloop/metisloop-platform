package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.AgentEvent
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.browserAgentRunCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepStarted

class ProcessBrowserAgentRunStep(val browserAgentRunner: BrowserAgentRunner) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        if (!browserAgentRunner.isRunning()) {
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
                listOf(scenarioRunnerEvent { agentRunCompleted = browserAgentRunCompleted {} })
            }

            event.hasRunFailed() -> {
                logError("Agent run failed: ${event.runFailed.status.errorMessage}")
                emptyList() // TODO: add error event later
            }

            else -> {
                logWarn("Unknown agent event type received")
                emptyList()
            }
        }
}
