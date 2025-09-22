package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.prompt.TemplateEngine
import metisloop.workflows.flows.scenariorunner.*
import metisloop.workflows.flows.scenariorunner.model.*
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.BrowserAgentRunCompletedKt.browserHistory
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.browserAgentRunCompleted

private const val PROMPT_TEMPLATE = "RunBrowserAgent"

class RunBrowserAgent(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val browserService = nodeContext.browserUseServiceClient.service()
        val sessionId = aggregate.progressState.browserSessionId
        val currentStepIndex = aggregate.progressState.currentStepIndex

        // Get current objective and step details
        val currentObj = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveGoal = currentObj.goal
        val objectiveAssertion = currentObj.assertion

        val currentStep = aggregate.getCurrentStepData() ?: return emptyList()

        val totalSteps =
            when {
                aggregate.isRegression() -> currentObj.stepsCount
                aggregate.isExploratory() -> aggregate.preparedSteps?.stepsCount ?: 0
                else -> 0
            }

        // For simplicity, we'll assume no previous steps executed in this refactored version
        // In a full implementation, you might track execution history differently
        val executedStepsText = "No steps have been executed yet."
        val isFinalStep = currentStepIndex + 1 == totalSteps

        val prompt =
            TemplateEngine.render(PROMPT_TEMPLATE) {
                listOf(
                    "objectiveGoal" to objectiveGoal,
                    "currentStepNumber" to (currentStepIndex + 1).toString(),
                    "totalSteps" to totalSteps.toString(),
                    "executedStepsText" to executedStepsText,
                    "currentStepDescription" to currentStep.description,
                    "objectiveAssertion" to objectiveAssertion,
                    "isFinalStep" to isFinalStep.toString(),
                )
            }

        logInfo("Executing browser step: ${currentStep.description}")

        // Execute the current step
        val runResult = browserService.runAgent<String>(sessionId, prompt)

        logInfo("Browser step completed - Task completed: ${runResult.taskCompleted}")
        logInfo("Run ID: ${runResult.runId}")

        // Create BrowserAgentRunCompleted event with the full browser agent state
        val browserAgentRunCompletedEvent = scenarioRunnerEvent {
            this.browserAgentRunCompleted = browserAgentRunCompleted {
                this.runId = runResult.runId
                // Use the passed field from the nested RunResult for task completion
                this.taskCompleted = runResult.taskCompleted

                // Handle response content - runResult.result is the actual response content
                this.details = runResult.result ?: " No details provided"

                // Add step history
                runResult.stepHistory.stepsList.forEach { step ->
                    this.browserHistory.add(
                        browserHistory {
                            this.urlVisited = step.urlVisited
                            this.thought =
                                if (step.hasThoughts()) {
                                    step.outputs.thinking
                                } else {
                                    ""
                                }
                            this.memory =
                                if (step.hasOutputs()) {
                                    step.outputs.memory ?: ""
                                } else {
                                    ""
                                }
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
}
