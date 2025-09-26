package metisloop.workflows.flows.scenariorunner

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.buildFlow
import metisloop.workflow.graph.builder.FluentLoopBuilder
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
        private const val START_BROWSER_AGENT = "start-browser-agent"
        private const val START_OBJECTIVE = "start-objective"
        private const val START_BROWSER_AGENT_RUN = "start-browser-agent-run"
        private const val PROCESS_BROWSER_RUN_STEP = "process-browser-run-step"
        private const val STOP_BROWSER_AGENT_RUN = "stop-browser-agent-run"
        private const val COMPLETE_OBJECTIVE = "complete-objective"
        private const val STOP_BROWSER_AGENT = "stop-browser-agent"
        private const val HANDLE_ERROR = "handle-error"
        private const val FINISH_SCENARIO_RUNNER = "finish-scenario-runner"

        // Configuration constants
        private const val BROWSER_AGENT_START_RETRIES = 3
    }

    override fun name() = FlowName.SCENARIO_RUNNER_V1

    override fun build() =
        buildFlow()
            // Phase 1: Initialize scenario execution
            .start(nodeId = START_SCENARIO_RUNNER) { commands.startScenarioRunner() }
            .step(nodeId = START_BROWSER_AGENT, retries = BROWSER_AGENT_START_RETRIES) {
                commands.startBrowserAgent()
            }
            // Phase 2: Process all objectives
            .whileTrue({ it.hasMoreObjectivesToProcess() }) { objLoop ->
                buildObjectiveProcessingLoop(objLoop)
            }
            // Phase 3: Cleanup and finalization
            .step(nodeId = STOP_BROWSER_AGENT) { commands.stopBrowserAgent() }
            .onError(nodeId = HANDLE_ERROR) { commands.handleScenarioError() }
            .finish(nodeId = FINISH_SCENARIO_RUNNER) { commands.finishScenarioRunner() }
            .build()

    private fun buildObjectiveProcessingLoop(
        loop: FluentLoopBuilder<ScenarioRunnerInput, ScenarioRunnerAggregate, ScenarioRunnerEvent>
    ) = run {
        loop.step(nodeId = START_OBJECTIVE) { commands.startObjective() }
        loop.step(nodeId = START_BROWSER_AGENT_RUN) { commands.startBrowserRun() }

        // Process browser agent steps until the run completes
        loop.whileTrue({ it.isBrowserAgentRunning() }) { stepLoop ->
            stepLoop.step(nodeId = PROCESS_BROWSER_RUN_STEP) { commands.processBrowserRunStep() }
        }

        loop.step(nodeId = STOP_BROWSER_AGENT_RUN) { commands.stopBrowserRun() }
        loop.step(nodeId = COMPLETE_OBJECTIVE) { commands.completeObjective() }
    }
}

// aggregate extension functions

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
