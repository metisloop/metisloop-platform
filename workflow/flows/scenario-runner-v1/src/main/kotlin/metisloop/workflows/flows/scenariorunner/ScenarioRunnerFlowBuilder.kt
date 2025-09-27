package metisloop.workflows.flows.scenariorunner

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.buildFlow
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
        private const val COMPLETE_OBJECTIVE = "complete-objective"
        private const val HANDLE_ERROR = "handle-error"
        private const val FINISH_SCENARIO_RUNNER = "finish-scenario-runner"
    }

    override fun name() = FlowName.SCENARIO_RUNNER_V1

    override fun build() =
        buildFlow()
            .start(nodeId = START_SCENARIO_RUNNER) { commands.startScenarioRunner() }
            .whileTrue({
                it.hasMoreObjectivesToProcess()
            }) { objLoop ->

                objLoop.step(nodeId = START_NEXT_OBJECTIVE) { commands.startNextObjective() }

                objLoop.whileTrue({
                    it.isObjectiveRunning()
                }) { stepLoop ->
                    stepLoop.step(nodeId = PROCESS_CURRENT_OBJECTIVE) {
                        commands.processCurrentObjective()
                    }
                }
            }
            .onError(nodeId = HANDLE_ERROR) { commands.handleScenarioError() }
            .finish(nodeId = FINISH_SCENARIO_RUNNER) { commands.finishScenarioRunner() }
            .build()
}

// aggregate extension functions

internal fun ScenarioRunnerAggregate.hasMoreObjectivesToProcess(): Boolean {
    val totalObjectives = inputs.objectivesCount
    val currentIndex = progressState.currentObjectiveIndex
    val bool = currentIndex < totalObjectives
    println("DEBUG: hasMoreObjectivesToProcess - currentIndex=$currentIndex, total=$totalObjectives, result=$bool")
    return bool
}

internal fun ScenarioRunnerAggregate.isObjectiveRunning(): Boolean {
    val running = progressState.agentRunning
    println("DEBUG: isObjectiveRunning - agentRunning=$running")
    return running
}

internal fun ScenarioRunnerAggregate.getCurrentObjective():
    ScenarioRunnerAggregate.ScenarioInputs.Objective? {
    val currentIndex = progressState.currentObjectiveIndex
    val objectives = inputs.objectivesList
    return if (currentIndex < objectives.size) objectives[currentIndex] else null
}
