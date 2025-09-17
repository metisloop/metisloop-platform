package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.*
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.BrowserAgentRunCompletedKt.browserHistory
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.browserAgentRunCompleted

class RunBrowserAgent(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val browserService = nodeContext.browserUseServiceClient.service()
        val sessionId = aggregate.progressState.browserSessionId
        val currentStepIndex = aggregate.progressState.currentStepIndex

        // Get current objective and step details
        val (objectiveGoal, objectiveAssertion) =
            when {
                aggregate.isRegression() -> {
                    val obj = aggregate.getCurrentRegressionObjective() ?: return emptyList()
                    obj.goal to obj.assertion
                }
                aggregate.isExploratory() -> {
                    val obj = aggregate.getCurrentExplorativeObjective() ?: return emptyList()
                    obj.goal to obj.assertion
                }
                else -> return emptyList()
            }

        val currentStep = aggregate.getCurrentStepData() ?: return emptyList()

        val totalSteps =
            when {
                aggregate.isRegression() ->
                    aggregate.getCurrentRegressionObjective()?.stepsCount ?: 0
                aggregate.isExploratory() -> aggregate.preparedSteps?.stepsCount ?: 0
                else -> 0
            }

        // For simplicity, we'll assume no previous steps executed in this refactored version
        // In a full implementation, you might track execution history differently
        val executedStepsText = "No steps have been executed yet."

        val prompt =
            """
                OBJECTIVE: $objectiveGoal

                PROGRESS: This is step ${currentStepIndex + 1} out of $totalSteps

                COMPLETED STEPS:
                $executedStepsText

                CURRENT TASK:
                Execute ONLY this step: ${currentStep.description}

                IMPORTANT INSTRUCTIONS:
                - Do not execute any additional steps beyond the current task
                - Focus solely on completing the specified step
                - Use browser automation to interact with web pages as needed
                ${if (currentStepIndex + 1 == totalSteps) "- This is the FINAL step. The task is complete only if: $objectiveAssertion" else ""}

                Please execute the current step and provide details about what actions you took.
            """
                .trimIndent()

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
}
