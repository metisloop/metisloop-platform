package metisloop.workflows.flows.scenariosimulation.steps

import kotlin.random.Random
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflows.flows.scenariosimulation.domain.*
import metisloop.workflows.flows.scenariosimulation.domain.ScenarioSimulationEventKt.stepExecuted
import metisloop.workflows.flows.scenariosimulation.getCurrentObjectiveStatus

class ExecuteStep : StepNodeVerticle<ScenarioSimulationAggregate, ScenarioSimulationEvent>() {

    override fun onStep(aggregate: ScenarioSimulationAggregate): List<ScenarioSimulationEvent> =
        buildList {
            val currentObjectiveStatus = aggregate.getCurrentObjectiveStatus() ?: return emptyList()
            val objectiveIndex = aggregate.currentObjectiveIndex
            val stepIndex = aggregate.currentStepIndex

            if (stepIndex >= currentObjectiveStatus.stepsCount) return emptyList()

            val step = currentObjectiveStatus.stepsList[stepIndex]

            // Simulate random pass/fail (configurable probability - 70% pass rate by default)
            val passed = Random.nextDouble() < 0.7
            val resultMessage =
                if (passed) {
                    generatePassMessage(step.stepName)
                } else {
                    generateFailMessage(step.stepName)
                }

            add(
                scenarioSimulationEvent {
                    this.stepExecuted = stepExecuted {
                        this.objectiveIndex = objectiveIndex
                        this.stepIndex = stepIndex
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
