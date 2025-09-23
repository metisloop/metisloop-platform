package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseruse.api.AgentEvent
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.model.*
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.browserAgentRunCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepStarted

class HandleAgentStep(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    private lateinit var eventIterator: Iterator<AgentEvent>
    private var streaming = false

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val browserService = nodeContext.browserUseServiceClient.service()
        val sessionId = aggregate.progressState.browserSessionId

        // Get current objective to create prompt
        val currentObj = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveGoal = currentObj.goal
        val objectiveAssertion = currentObj.assertion

        // Get or create iterator for this session
        if (!streaming) {
            logInfo("Creating new agent stream for objective: $objectiveGoal")
            val prompt =
                """
                Your task is to complete this objective: $objectiveGoal
                When completed, the result should satisfy: $objectiveAssertion
                
            """
                    .trimIndent()

            // Create new iterator by calling streamRunAgent
            eventIterator = browserService.streamRunAgent<String>(sessionId, prompt)
            streaming = true
        }

        // Check if iterator has more events
        if (!eventIterator.hasNext()) {
            logInfo("Agent stream completed, no more events")
            // Clean up iterator
            streaming = false

            val browserAgentRunCompletedEvent = scenarioRunnerEvent {
                this.browserAgentRunCompleted = browserAgentRunCompleted {}
            }
            return listOf(browserAgentRunCompletedEvent)
        }

        // Get next event from iterator
        val event = eventIterator.next()

        return when {
            event.hasRunStepStarted() -> {
                val stepStarted = event.runStepStarted
                logInfo("Agent step started: ${stepStarted.taskDescription}")

                val stepNumber = aggregate.progressState.currentStepIndex + 1
                val currentObj = aggregate.getCurrentObjective()

                val objectiveStepStartedEvent = scenarioRunnerEvent {
                    this.stepStarted = objectiveStepStarted {
                        this.objectiveId = currentObj?.id ?: ""
                        this.stepNumber = stepNumber
                        this.currentUrl = "" // Will be filled in by agent
                        this.taskDescription = stepStarted.taskDescription ?: ""
                    }
                }

                listOf(objectiveStepStartedEvent)
            }
            event.hasRunStepCompleted() -> {
                val stepCompleted = event.runStepCompleted
                logInfo("Agent step completed: ${stepCompleted.thinking}")

                val stepNumber = aggregate.progressState.currentStepIndex + 1
                val currentObj = aggregate.getCurrentObjective()

                val objectiveStepCompletedEvent = scenarioRunnerEvent {
                    this.stepCompleted = objectiveStepCompleted {
                        this.objectiveId = currentObj?.id ?: ""
                        this.stepNumber = stepNumber
                        if (stepCompleted.hasUrlVisited()) {
                            this.urlVisited = stepCompleted.urlVisited
                        }
                        if (stepCompleted.hasScreenshotUrl()) {
                            this.screenshotUrl = stepCompleted.screenshotUrl
                        }
                        if (stepCompleted.hasThinking()) {
                            this.thinking = stepCompleted.thinking
                        }
                        if (stepCompleted.hasPreviousGoalEvaluation()) {
                            this.previousGoalEvaluation = stepCompleted.previousGoalEvaluation
                        }
                        if (stepCompleted.hasMemoryUpdate()) {
                            this.memoryUpdate = stepCompleted.memoryUpdate
                        }
                        if (stepCompleted.hasNextGoal()) {
                            this.nextGoal = stepCompleted.nextGoal
                        }
                    }
                }

                listOf(objectiveStepCompletedEvent)
            }
            event.hasRunCompleted() -> {
                val completed = event.runCompleted
                logInfo("Agent run completed - Task completed: ${completed.taskCompleted}")

                // Clean up iterator since run is completed
                streaming = false

                val browserAgentRunCompletedEvent = scenarioRunnerEvent {
                    this.browserAgentRunCompleted = browserAgentRunCompleted {}
                }

                listOf(browserAgentRunCompletedEvent)
            }
            event.hasRunFailed() -> {
                val failed = event.runFailed
                logError("Agent run failed: ${failed.status.errorMessage}")

                // Clean up iterator
                streaming = false

                // For now, return empty list - could add error handling event later
                return emptyList()
            }
            else -> {
                logWarn("Unknown agent event type received")
                emptyList()
            }
        }
    }
}
