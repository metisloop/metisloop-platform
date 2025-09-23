package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseruse.api.AgentEvent
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.browserAgentRunCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepStarted

class ProcessBrowserAgentRunStep(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    private lateinit var eventIterator: Iterator<AgentEvent>
    private var streaming = false

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val browserService = nodeContext.browserUseServiceClient.service()
        val sessionId = aggregate.progressState.browserSessionId

        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()

        if (!streaming) {
            logInfo("Creating new agent stream for objective: ${currentObjective.goal}")

            val prompt =
                """
                Your task is to complete this objective: ${currentObjective.goal}
                When completed, the result should satisfy: ${currentObjective.assertion}
            """
                    .trimIndent()

            eventIterator = browserService.streamRunAgent<String>(sessionId, prompt)
            streaming = true
        }

        if (!eventIterator.hasNext()) {
            logInfo("Agent stream completed, no more events")
            streaming = false

            return listOf(scenarioRunnerEvent { agentRunCompleted = browserAgentRunCompleted {} })
        }

        return handleAgentEvent(eventIterator.next(), aggregate)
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

                logInfo("Agent step started: ${step.taskDescription}")

                listOf(
                    scenarioRunnerEvent {
                        stepStarted = objectiveStepStarted {
                            objectiveId = obj?.id.orEmpty()
                            this.stepNumber = stepNumber
                            currentUrl = "" // Filled by agent later
                            taskDescription = step.taskDescription.orEmpty()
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
                streaming = false

                listOf(scenarioRunnerEvent { agentRunCompleted = browserAgentRunCompleted {} })
            }

            event.hasRunFailed() -> {
                logError("Agent run failed: ${event.runFailed.status.errorMessage}")
                streaming = false
                emptyList() // TODO: add error event later
            }

            else -> {
                logWarn("Unknown agent event type received")
                emptyList()
            }
        }
}
