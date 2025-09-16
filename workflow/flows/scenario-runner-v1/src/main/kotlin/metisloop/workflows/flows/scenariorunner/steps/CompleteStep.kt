package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.getCurrentObjectiveStatus
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.stepCompleted

class CompleteStep : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjectiveStatus = aggregate.getCurrentObjectiveStatus() ?: return emptyList()
        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveId = currentObjective.id

        // Find the step that was just executed by the browser agent
        val step =
            currentObjectiveStatus.stepsList.firstOrNull { it.executed } ?: return emptyList()

        add(
            scenarioRunnerEvent {
                this.stepCompleted = stepCompleted {
                    this.objectiveId = objectiveId
                    this.stepId = step.stepId
                    this.stepNumber = step.stepNumber
                    this.stepName = step.stepName
                    this.passed = step.passed
                    this.details = step.resultMessage

                    // Add browser execution assets
                    this.assets =
                        ScenarioRunnerEventKt.StepCompletedKt.stepAssets {
                            this.screenshotUrls.addAll(step.screenshotUrlsList)
                            if (step.hasGifUrl()) {
                                this.gifUrl = step.gifUrl
                            }
                        }
                }
            }
        )
    }
}
