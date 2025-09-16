package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.getCurrentObjectiveStatus
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.BrowserAgentRunCompletedKt.browserHistory
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.browserAgentRunCompleted

class RunBrowserAgent(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val browserService = nodeContext.browserUseServiceClient.service()
        val sessionId = aggregate.browserSessionId

        val currentObjectiveStatus = aggregate.getCurrentObjectiveStatus() ?: return emptyList()

        // Find the next unexecuted step
        val currentStep =
            currentObjectiveStatus.stepsList.firstOrNull { !it.executed } ?: return emptyList()

        val prompt =
            """
            ONLY execute this step, do not execute any additional steps: ${currentStep.stepDescription}
            
            Return when the step passed or failed, with addition details in the message about the run, and why it passed or not 
        """
                .trimIndent()

        logInfo("Executing browser step: ${currentStep.stepDescription}")

        // Execute the current step
        val runResult = browserService.runAgent<RunResult>(sessionId, prompt)

        logInfo("Browser step completed - Task completed: ${runResult.taskCompleted}")
        logInfo("Run ID: ${runResult.runId}")

        // Create BrowserAgentRunCompleted event with the full browser agent state
        val browserAgentRunCompletedEvent = scenarioRunnerEvent {
            this.browserAgentRunCompleted = browserAgentRunCompleted {
                this.runId = runResult.runId
                // Use the passed field from the nested RunResult for task completion
                this.taskCompleted = runResult.result?.passed ?: runResult.taskCompleted

                // Handle response content - runResult.result is the actual response content
                runResult.result?.let { result -> this.details = result.details }

                // Add step history
                runResult.stepHistory.stepsList.forEach { step ->
                    this.browserHistory.add(
                        browserHistory {
                            this.urlVisited = step.urlVisited
                            this.thought = step.thought
                            this.memory = step.memory
                            this.action = step.action
                            if (step.hasScreenshotUrl()) {
                                this.screenshotUrl = step.screenshotUrl
                            }
                        }
                    )
                }

                // Add GIF URL if available
                if (runResult.stepHistory.hasGifUrl()) {
                    this.gifUrl = runResult.stepHistory.gifUrl
                }
            }
        }

        return listOf(browserAgentRunCompletedEvent)
    }

    data class RunResult(val passed: Boolean, val details: String)
}
