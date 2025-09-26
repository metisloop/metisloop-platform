package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.AgentEvent
import metisloop.workflow.flows.shared.NodeContext

/**
 * Factory for scenario runner workflow commands.
 *
 * Provides consistent naming and organization of commands used throughout the scenario runner
 * workflow execution.
 */
class ScenarioRunnerCommands(private val nodeContext: NodeContext) {
    private val objectiveRunner = ObjectiveRunner(nodeContext)

    // Scenario lifecycle commands
    fun startScenarioRunner() = StartScenarioRunner()

    fun finishScenarioRunner() = FinishScenarioRunner()

    fun handleScenarioError() = HandleScenarioError()

    // Browser agent session commands
    fun startBrowserAgent() = StartBrowserAgent(nodeContext)

    fun stopBrowserAgent() = StopBrowserSession(nodeContext)

    // Objective lifecycle commands
    fun startObjective() = StartObjective(objectiveRunner, nodeContext)


    // Browser agent run commands (per-objective execution)


    fun processObjectiveRunStep() = StepBrowserAgentRun(objectiveRunner)
}

class ObjectiveRunner(context: NodeContext) {
    val browserAgentService = context.browserAgentServiceClient.service()

    var eventIterator: Iterator<AgentEvent>? = null

    fun startRun(sessionId: String, prompt: String) {
        eventIterator = browserAgentService.streamRunAgent<ObjectiveResult>(sessionId, prompt)
    }

    fun isRunning() = eventIterator?.hasNext() ?: false

    fun nextEvent() = eventIterator?.next()!!

    fun stopRun() {
        eventIterator = null
    }

    class ObjectiveResult(val completed: Boolean, val details: String)
}
