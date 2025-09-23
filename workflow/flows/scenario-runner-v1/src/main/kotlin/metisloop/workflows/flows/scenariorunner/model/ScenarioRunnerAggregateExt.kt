package metisloop.workflows.flows.scenariorunner.model

import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerAggregate

internal fun ScenarioRunnerAggregate.hasMoreObjectivesToProcess(): Boolean {
    val totalObjectives = inputs.objectivesCount
    return progressState.currentObjectiveIndex < totalObjectives
}

internal fun ScenarioRunnerAggregate.isBrowserAgentRunning(): Boolean {
    return progressState.agentRunning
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

// Helper function to get current step number
internal fun ScenarioRunnerAggregate.getCurrentStepNumber(): Int {
    return progressState.currentStepIndex + 1
}
