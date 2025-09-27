package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.AgentEvent
import metisloop.workflow.flows.shared.NodeContext

class ScenarioRunnerCommands(private val nodeContext: NodeContext) {
    private val objectiveRunner = ObjectiveRunner(nodeContext)

    fun startScenarioRunner() = StartScenarioRunner(nodeContext)

    fun finishScenarioRunner() = FinishScenarioRunner(nodeContext)

    fun handleScenarioError() = HandleScenarioError(nodeContext)

    fun startNextObjective() = StartNextObjective(objectiveRunner, nodeContext)

    fun processCurrentObjective() = ProcessCurrentObjective(objectiveRunner)
}

class ObjectiveRunner(context: NodeContext) {
    private val browserAgentService = context.browserAgentServiceClient.service()
    private var eventIterator: Iterator<AgentEvent>? = null
    private var isRunning = false

    fun startRun(sessionId: String, prompt: String) {
        eventIterator = browserAgentService.streamRunAgent<String>(sessionId, prompt)
        isRunning = true
    }

    fun isRunning(): Boolean {
        if (!isRunning) return false
        return try {
            eventIterator?.hasNext() == true
        } catch (e: Exception) {
            e.printStackTrace()
            stopRun()
            false
        }
    }

    fun nextEvent(): AgentEvent? {
        if (!isRunning) return null
        return try {
            eventIterator?.takeIf { it.hasNext() }?.next()
        } catch (e: Exception) {
            e.printStackTrace()
            stopRun()
            null
        }
    }

    fun stopRun() {
        eventIterator = null
        isRunning = false
    }
}
