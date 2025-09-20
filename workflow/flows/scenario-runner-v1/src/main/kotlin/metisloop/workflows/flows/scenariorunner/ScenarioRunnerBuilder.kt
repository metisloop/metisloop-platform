package metisloop.workflows.flows.scenariorunner

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.buildFlow
import metisloop.workflows.flows.scenariorunner.commands.ScenarioRunnerCommands
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerAggregate
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput

class ScenarioRunnerBuilder(nodeContext: NodeContext) :
    FlowBuilder<ScenarioRunnerInput, ScenarioRunnerAggregate, ScenarioRunnerEvent> {

    private val commands = ScenarioRunnerCommands(nodeContext)

    override fun name() = FlowName.SCENARIO_RUNNER_V1

    override fun build() =
        buildFlow()
            .start("start-scenario-runner") { commands.startScenarioRunner() }
            .step("start-browser-agent") { commands.startBrowserAgent() }
            .whileTrue({ it.hasMoreObjectivesToProcess() }) { objLoop ->
                objLoop.step("start-objective") { commands.startObjective() }
                objLoop.route({ it.isExploratory() }) { route ->
                    route.step("generate-exploratory-steps") { commands.generateExploratorySteps() }
                }
                objLoop.route({ it.isRegression() }) { route ->
                    route.step("publish-regression-steps") { commands.publishRegressionSteps() }
                }

                objLoop.whileTrue({ it.hasMoreStepsInCurrentObjective() }) { stepLoop ->
                    stepLoop.step("start-step") { commands.startStep() }
                    stepLoop.step("run-browser-agent") { commands.runBrowserAgent() }
                    stepLoop.step("complete-step") { commands.completeStep() }
                }

                objLoop.step("complete-objective") { commands.completeObjective() }
            }
            .step("stop-browser-agent") { commands.stopBrowserAgent() }
            .onError("handle-error") { commands.handleScenarioError() }
            .finish("finish-scenario-runner") { commands.finishScenarioRunner() }
            .build()
}

internal fun ScenarioRunnerAggregate.hasMoreObjectivesToProcess(): Boolean {
    val totalObjectives = inputs.objectivesCount
    return progressState.currentObjectiveIndex < totalObjectives
}

internal fun ScenarioRunnerAggregate.hasMoreStepsInCurrentObjective(): Boolean {
    val currentStepIndex = progressState.currentStepIndex

    return if (isRegression()) {
        // For regression, check if there are more steps in the current objective
        val currentObjective = getCurrentObjective() ?: return false
        currentStepIndex < currentObjective.stepsCount
    } else {
        // For exploratory, check if there are more prepared steps to execute
        if (!hasPreparedSteps()) return false
        currentStepIndex < preparedSteps.stepsCount
    }
}

internal fun ScenarioRunnerAggregate.getCurrentObjective():
    ScenarioRunnerAggregate.ScenarioInputs.Objective? {
    val currentIndex = progressState.currentObjectiveIndex
    val objectives = inputs.objectivesList
    return if (currentIndex < objectives.size) objectives[currentIndex] else null
}

internal fun ScenarioRunnerAggregate.getCurrentObjectiveId(): String? {
    return getCurrentObjective()?.id
}

internal fun ScenarioRunnerAggregate.getCurrentObjectiveStatus():
    ScenarioRunnerAggregate.ObjectiveResult? {
    // Return the last objective result if it matches the current objective
    val currentObjectiveId = getCurrentObjectiveId() ?: return null

    return if (hasLastObjectiveResult() && lastObjectiveResult.objectiveId == currentObjectiveId) {
        lastObjectiveResult
    } else {
        null
    }
}

internal fun ScenarioRunnerAggregate.isExploratory(): Boolean {
    return inputs.type ==
        ScenarioRunnerAggregate.ScenarioInputs.ScenarioType.SCENARIO_TYPE_EXPLORATORY
}

internal fun ScenarioRunnerAggregate.isRegression(): Boolean {
    return inputs.type ==
        ScenarioRunnerAggregate.ScenarioInputs.ScenarioType.SCENARIO_TYPE_REGRESSION
}

// Data class to unify step access
data class StepData(val id: String, val name: String, val description: String, val stepNumber: Int)

// Helper function to get current step as unified data
internal fun ScenarioRunnerAggregate.getCurrentStepData(): StepData? {
    val currentStepIndex = progressState.currentStepIndex

    return when {
        isRegression() -> {
            val obj = getCurrentObjective() ?: return null
            if (currentStepIndex < obj.stepsCount) {
                val step = obj.stepsList[currentStepIndex]
                // Use currentStepIndex + 1 for 1-based step numbering to match events
                StepData(step.id, step.name, step.description, currentStepIndex + 1)
            } else null
        }
        isExploratory() -> {
            if (!hasPreparedSteps()) return null
            val preparedSteps = preparedSteps.stepsList
            if (currentStepIndex < preparedSteps.size) {
                val step = preparedSteps[currentStepIndex]
                // Use currentStepIndex + 1 for 1-based step numbering to match events
                StepData(step.id, step.name, step.description, currentStepIndex + 1)
            } else null
        }
        else -> null
    }
}
