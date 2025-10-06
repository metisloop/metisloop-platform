package metisloop.workflows.flows.scenariorunner

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.buildFlow
import metisloop.workflow.graph.WorkflowGraph
import metisloop.workflows.flows.scenariorunner.commands.ScenarioRunnerCommands
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerAggregate
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput

class ScenarioRunnerFlowBuilder(nodeContext: NodeContext) :
    FlowBuilder<ScenarioRunnerInput, ScenarioRunnerAggregate, ScenarioRunnerEvent> {

    private val commands = ScenarioRunnerCommands(nodeContext)

    companion object {
        // Node IDs for workflow steps
        private const val START_SCENARIO_RUNNER = "start-scenario-runner"
        private const val START_NEXT_OBJECTIVE = "start-next-objective"
        private const val PROCESS_CURRENT_OBJECTIVE = "process-current-objective"
        private const val HANDLE_ERROR = "handle-error"
        private const val FINISH_SCENARIO_RUNNER = "finish-scenario-runner"
        private const val GENERATE_OBJECTIVE_THINKING = "generate-objective-thinking"
        private const val GENERATE_SCENARIO_THINKING = "generate-scenario-thinking"
        private const val GENERATE_OBJECTIVE_STEP_THINKING = "generate-objective-step-thinking"
    }

    override fun name() = FlowName.SCENARIO_RUNNER_V1

    override fun build():
        WorkflowGraph<ScenarioRunnerInput, ScenarioRunnerAggregate, ScenarioRunnerEvent> =
        buildFlow()
            .start(nodeId = START_SCENARIO_RUNNER) { commands.startScenarioRunner() }
            .step(nodeId = GENERATE_SCENARIO_THINKING) { commands.generateScenarioThinking() }
            .whileTrue({ it.hasMoreObjectivesToProcess() && !it.hasFailedObjective() }) { objLoop ->
                objLoop.step(nodeId = START_NEXT_OBJECTIVE) { commands.startNextObjective() }
                objLoop.step(nodeId = GENERATE_OBJECTIVE_THINKING) {
                    commands.generateObjectiveThinking()
                }
                objLoop.whileTrue({ it.isCurrentObjectiveRunning() }) { processLoop ->
                    processLoop.step(nodeId = PROCESS_CURRENT_OBJECTIVE) {
                        commands.processCurrentObjective()
                    }
                    processLoop.route({
                        it.isObjectiveStepCompleted() && it.isCurrentObjectiveRunning()
                    }) { route ->
                        route.step(GENERATE_OBJECTIVE_STEP_THINKING) {
                            commands.generateObjectiveStepThinking()
                        }
                    }
                }
            }
            .route({ !it.hasMoreObjectivesToProcess() && it.allObjectivesPassed() }) { route ->
                route.step("pass-scenario") { commands.passScenario() }
            }
            .route({ it.anyObjectiveFailed() }) { route ->
                route.step("fail-scenario") { commands.failScenario() }
            }
            .onError(nodeId = HANDLE_ERROR) { commands.handleScenarioError() }
            .finish(nodeId = FINISH_SCENARIO_RUNNER) { commands.finishScenarioRunner() }
            .build()
}

// aggregate extension functions
internal fun ScenarioRunnerAggregate.hasMoreObjectivesToProcess(): Boolean {
    val totalObjectives = inputs.objectivesCount
    val currentIndex = progressState.currentObjectiveIndex
    return currentIndex < totalObjectives
}

internal fun ScenarioRunnerAggregate.isCurrentObjectiveRunning(): Boolean {
    return progressState.agentRunning
}

internal fun ScenarioRunnerAggregate.isObjectiveStepRunning(): Boolean {
    return progressState.objectiveStepRunning
}

internal fun ScenarioRunnerAggregate.isObjectiveStepCompleted(): Boolean {
    // A step is completed if we have steps in the current objective state
    val currentObjectiveIndex = progressState.currentObjectiveIndex
    return currentObjectiveIndex < objectiveStatesCount &&
        objectiveStatesList[currentObjectiveIndex].stepsCount > 0 &&
        !progressState.objectiveStepRunning
}

internal fun ScenarioRunnerAggregate.getCurrentObjective():
    ScenarioRunnerAggregate.ScenarioInputs.Objective? {
    val currentIndex = progressState.currentObjectiveIndex
    val objectives = inputs.objectivesList
    return if (currentIndex < objectives.size) objectives[currentIndex] else null
}

internal fun ScenarioRunnerAggregate.allObjectivesPassed(): Boolean {
    // Check if we've processed all objectives and all of them passed
    val totalObjectives = inputs.objectivesCount
    val currentIndex = progressState.currentObjectiveIndex

    // Only return true if we've completed all objectives and all states are present and passed
    return currentIndex >= totalObjectives &&
        objectiveStatesCount == totalObjectives &&
        objectiveStatesList.all { it.passed }
}

internal fun ScenarioRunnerAggregate.anyObjectiveFailed(): Boolean {
    return objectiveStatesList.any { !it.passed }
}

internal fun ScenarioRunnerAggregate.hasFailedObjective(): Boolean {
    return anyObjectiveFailed()
}
