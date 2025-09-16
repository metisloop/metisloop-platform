package metisloop.workflows.flows.scenariorunner.commands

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

        val executedSteps = currentObjectiveStatus.stepsList.filter { it.executed }
        val totalSteps = currentObjectiveStatus.stepsList.size
        val currentStepIndex = currentObjectiveStatus.stepsList.indexOf(currentStep) + 1

        val executedStepsText =
            if (executedSteps.isEmpty()) {
                "No steps have been executed yet."
            } else {
                executedSteps
                    .mapIndexed { index, step -> "${index + 1}. ${step.stepDescription}" }
                    .joinToString("\n")
            }

        val prompt =
            """
                OBJECTIVE: ${currentObjectiveStatus.objectiveGoal}

                PROGRESS: This is step $currentStepIndex out of $totalSteps

                COMPLETED STEPS:
                $executedStepsText

                CURRENT TASK:
                Execute ONLY this step: ${currentStep.stepDescription}

                IMPORTANT INSTRUCTIONS:
                - Do not execute any additional steps beyond the current task
                - Focus solely on completing the specified step
                - Use browser automation to interact with web pages as needed
                ${if (currentStepIndex == totalSteps) "- This is the FINAL step. The task is complete only if: ${currentObjectiveStatus.objectiveAssertion}" else ""}

                Please execute the current step and provide details about what actions you took.
            """
                .trimIndent()

        logInfo("Executing browser step: ${currentStep.stepDescription}")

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
