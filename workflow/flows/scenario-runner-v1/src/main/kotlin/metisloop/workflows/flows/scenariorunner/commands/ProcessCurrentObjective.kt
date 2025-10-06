package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.AgentEvent
import metisloop.services.browseragent.api.client.getTypedResult
import metisloop.workflow.domain.NodeException
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepCompleted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.objectiveStepStarted

class ProcessCurrentObjective(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    companion object {
        private const val PERSONA_RUN_OBJECTIVE_TEMPLATE = "browser_agent_objective_prompt.peb"
    }

    private val browserAgentService = nodeContext.browserAgentServiceClient.service()
    private var eventIterator: Iterator<AgentEvent>? = null
    private var isRunning = false

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        // Start browser agent run if not already running
        if (!isRunning) {
            startBrowserAgentRun(aggregate)
        }

        if (!isRunning()) {
            logError("Browser agent is not running")
            throw NodeException("Browser agent is not running")
        }

        val event =
            nextEvent() ?: throw NodeException("Failed to get next event from browser agent")

        return handleAgentEvent(event, aggregate)
    }

    private fun startBrowserAgentRun(aggregate: ScenarioRunnerAggregate) {
        val currentObj = aggregate.getCurrentObjective() ?: return
        val objectiveGoal = currentObj.goal
        val objectiveAssertion = currentObj.assertion
        val sessionId = aggregate.progressState.browserSessionId

        val (_, prompt) =
            nodeContext.modelTemplateResolver.resolveTemplate(
                PERSONA_RUN_OBJECTIVE_TEMPLATE,
                mapOf("objective" to objectiveGoal, "assertion" to objectiveAssertion),
            )

        eventIterator = browserAgentService.streamRunAgent<ResultDetails>(sessionId, prompt)
        isRunning = true
    }

    private fun isRunning(): Boolean {
        if (!isRunning) return false
        return try {
            eventIterator?.hasNext() == true
        } catch (e: Exception) {
            e.printStackTrace()
            stopRun()
            false
        }
    }

    private fun nextEvent(): AgentEvent? {
        if (!isRunning) return null
        return try {
            eventIterator?.takeIf { it.hasNext() }?.next()
        } catch (e: Exception) {
            e.printStackTrace()
            stopRun()
            null
        }
    }

    private fun stopRun() {
        eventIterator = null
        isRunning = false
    }

    private fun handleAgentEvent(
        event: AgentEvent,
        aggregate: ScenarioRunnerAggregate,
    ): List<ScenarioRunnerEvent> =
        when {
            event.hasRunStepStarted() -> handleStepStarted(event.runStepStarted, aggregate)
            event.hasRunStepCompleted() -> handleStepCompleted(event.runStepCompleted, aggregate)
            event.hasRunCompleted() -> handleRunCompleted(event.runCompleted, aggregate)
            event.hasRunFailed() -> handleRunFailed(event.runFailed)
            else -> {
                logWarn("Unknown agent event type received")
                emptyList()
            }
        }

    private fun handleStepStarted(
        event: AgentEvent.AgentRunStepStarted,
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
        event: AgentEvent.AgentRunStepCompleted,
        aggregate: ScenarioRunnerAggregate,
    ): List<ScenarioRunnerEvent> {
        val obj = aggregate.getCurrentObjective()
        val stepNumber = aggregate.progressState.currentStepIndex + 1

        logInfo("Agent step completed: ${event.thinking}")

        return listOf(
            scenarioRunnerEvent {
                stepCompleted = objectiveStepCompleted {
                    objectiveId = obj?.id.orEmpty()
                    this.stepNumber = stepNumber
                    successful = true

                    if (event.hasUrlVisited()) urlVisited = event.urlVisited
                    if (event.hasScreenshotUrl()) screenshotUrl = event.screenshotUrl
                    if (event.hasThinking()) thinking = event.thinking
                    if (event.hasPreviousGoalEvaluation())
                        previousGoalEvaluation = event.previousGoalEvaluation
                    if (event.hasMemoryUpdate()) memoryUpdate = event.memoryUpdate
                    if (event.hasNextGoal()) nextGoal = event.nextGoal
                }
            }
        )
    }

    private fun handleRunCompleted(
        event: AgentEvent.AgentRunCompleted,
        aggregate: ScenarioRunnerAggregate,
    ): List<ScenarioRunnerEvent> {
        logInfo("Agent run completed - Task completed: ${event.taskCompleted}")
        stopRun()

        val currentObj = aggregate.getCurrentObjective() ?: return emptyList()

        //        val summary = event.getTypedResult<ResultSummary>()?.resultSummary ?: ""

        return listOf(
            scenarioRunnerEvent {
                objectiveCompleted = objectiveCompleted {
                    objectiveId = currentObj.id
                    objectiveGoal = currentObj.goal
                    objectiveAssertion = currentObj.assertion
                    overallPassed = event.taskCompleted
                    totalSteps = aggregate.progressState.currentStepIndex
                    passedSteps = aggregate.progressState.currentStepIndex
                    event.getTypedResult<ResultDetails>()?.let { this.details = it.resultDetails }
                }
            }
        )
    }

    private fun handleRunFailed(event: AgentEvent.AgentRunFailed): List<ScenarioRunnerEvent> {
        logError("Agent run failed: ${event.status.errorMessage}")
        stopRun()
        throw NodeException("Browser agent failed: ${event.status.errorMessage}")
    }

    private data class ResultDetails(val resultDetails: String)
}
