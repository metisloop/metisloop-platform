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
    private val browserAgentRunner = BrowserAgentRunner(nodeContext)

    // Scenario lifecycle commands
    fun startScenarioRunner() = StartScenarioRunner(nodeContext)

    fun finishScenarioRunner() = FinishScenarioRunner(nodeContext)

    fun handleScenarioError() = HandleScenarioError(nodeContext)

    // Objective lifecycle commands
    fun startNextObjective() = StartNextObjective(browserAgentRunner, nodeContext)

    fun processCurrentObjective() = ProcessCurrentObjective(browserAgentRunner)

    fun completeObjective() = CompleteObjective(nodeContext)
}

class BrowserAgentRunner(context: NodeContext) {
    val browserAgentService = context.browserAgentServiceClient.service()

    var eventIterator: Iterator<AgentEvent>? = null
    var isCurrentlyRunning: Boolean = false
    var hasEvents: Boolean = false

    fun startRun(sessionId: String, prompt: String) {
        eventIterator = browserAgentService.streamRunAgent<String>(sessionId, prompt)
        isCurrentlyRunning = true
        hasEvents = true // Assume we have events when we start
    }

    fun isRunning(): Boolean {
        if (!isCurrentlyRunning) return false

        // Check if iterator has more events without blocking
        val iterator = eventIterator ?: return false

        return try {
            hasEvents && iterator.hasNext()
        } catch (e: Exception) {
            // If hasNext throws an exception, assume no more events
            isCurrentlyRunning = false
            false
        }
    }

    fun nextEvent(): AgentEvent? {
        return if (isCurrentlyRunning) {
            try {
                val iterator = eventIterator
                if (iterator?.hasNext() == true) {
                    iterator.next()
                } else {
                    // No more events available
                    hasEvents = false
                    null
                }
            } catch (e: Exception) {
                // If iterator fails, stop running
                isCurrentlyRunning = false
                hasEvents = false
                null
            }
        } else {
            null
        }
    }

    fun stopRun() {
        eventIterator = null
        isCurrentlyRunning = false
        hasEvents = false
    }
}
