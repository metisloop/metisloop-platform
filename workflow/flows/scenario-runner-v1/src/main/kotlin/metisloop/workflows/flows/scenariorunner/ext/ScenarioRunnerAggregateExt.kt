package metisloop.workflows.flows.scenariorunner.ext

import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerAggregate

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

internal fun ScenarioRunnerAggregate.isExploratory(): Boolean {
    return inputs.type ==
        ScenarioRunnerAggregate.ScenarioInputs.ScenarioType.SCENARIO_TYPE_EXPLORATORY
}

internal fun ScenarioRunnerAggregate.isRegression(): Boolean {
    return inputs.type ==
        ScenarioRunnerAggregate.ScenarioInputs.ScenarioType.SCENARIO_TYPE_REGRESSION
}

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

// Data class to unify step access
data class StepData(val id: String, val name: String, val description: String, val stepNumber: Int)
