package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.getCurrentObjective
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.browserAgentRunStarted

class StartBrowserAgentRun(
    val browserAgentRunner: BrowserAgentRunner,
    private val nodeContext: NodeContext,
) : StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        logInfo("Starting browser agent run for current objective")

        val sessionId = aggregate.progressState.browserSessionId

        val currentObjective = aggregate.getCurrentObjective() ?: return emptyList()

        val prompt =
            nodeContext.modelTemplateResolver.resolveTemplate(
                "browser_agent_run_objectives.peb",
                mapOf(
                    "objective" to currentObjective.goal,
                    "assertion" to currentObjective.assertion,
                ),
            )

        browserAgentRunner.startRun(sessionId, prompt)

        val browserAgentRunStartedEvent = scenarioRunnerEvent {
            this.agentRunStarted = browserAgentRunStarted {}
        }

        return listOf(browserAgentRunStartedEvent)
    }
}
