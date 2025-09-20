package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.*
import metisloop.workflows.flows.scenariorunner.model.*
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.stepCompleted

class CompleteStep : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjectiveId = aggregate.getCurrentObjectiveId() ?: return emptyList()
        val currentStepIndex = aggregate.progressState.currentStepIndex

        // Get the current step
        val currentStep = aggregate.getCurrentStepData() ?: return emptyList()

        // Get execution results from browser agent
        val browserResult = aggregate.lastBrowserAgentResult
        val taskCompleted = aggregate.progressState.lastTaskCompleted
        val details = "Step execution ${if (taskCompleted) "completed successfully" else "failed"}"

        add(
            scenarioRunnerEvent {
                this.stepCompleted = stepCompleted {
                    this.objectiveId = currentObjectiveId
                    this.stepId = currentStep.id
                    this.stepNumber = currentStep.stepNumber
                    this.stepName = currentStep.name
                    this.passed = taskCompleted
                    this.details = details

                    // Add browser execution assets
                    if (browserResult != null) {
                        this.assets =
                            ScenarioRunnerEventKt.StepCompletedKt.stepAssets {
                                // Collect screenshot URLs from browser history
                                browserResult.browserStepHistoryList.forEach { step ->
                                    if (step.hasScreenshotUrl()) {
                                        this.screenshotUrls.add(step.screenshotUrl)
                                    }
                                }
                                if (browserResult.hasLastGifUrl()) {
                                    this.gifUrl = browserResult.lastGifUrl
                                }
                            }
                    }
                }
            }
        )
    }
}
