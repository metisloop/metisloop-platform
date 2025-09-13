package metisloop.workflows.flows.scenariorunner.steps

import kotlin.random.Random
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.getCurrentObjectiveStatus
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.stepCompleted

class CompleteScenarioStep : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> = buildList {
        val currentObjectiveStatus = aggregate.getCurrentObjectiveStatus() ?: return emptyList()
        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()
        val objectiveId = currentObjective.id

        // Find the next unexecuted step
        val step =
            currentObjectiveStatus.stepsList.firstOrNull { !it.executed } ?: return emptyList()

        // Simulate random pass/fail (configurable probability - 70% pass rate by default)
        val passed = Random.nextDouble() < 0.7
        val resultMessage =
            if (passed) {
                generatePassMessage(step.stepName)
            } else {
                generateFailMessage(step.stepName)
            }

        add(
            scenarioRunnerEvent {
                this.stepCompleted = stepCompleted {
                    this.objectiveId = objectiveId
                    this.stepId = step.stepId
                    this.stepNumber = step.stepNumber
                    this.stepName = step.stepName
                    this.passed = passed
                    this.resultMessage = resultMessage
                }
            }
        )
    }

    private fun generatePassMessage(stepName: String): String {
        val successMessages =
            listOf(
                "✅ Successfully completed",
                "✅ Passed validation",
                "✅ Operation successful",
                "✅ Step executed successfully",
                "✅ All checks passed",
            )
        return "${successMessages.random()}: $stepName"
    }

    private fun generateFailMessage(stepName: String): String {
        val failureMessages =
            listOf(
                "❌ Element not found",
                "❌ Validation failed",
                "❌ Timeout occurred",
                "❌ Assertion failed",
                "❌ Network error",
                "❌ Permission denied",
                "❌ Invalid state",
            )
        return "${failureMessages.random()}: $stepName"
    }
}
