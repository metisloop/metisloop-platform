package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.client.BrowserAgentService
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.prompt.TemplateEngine
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.browserAgentStarted

private const val PROMPT_TEMPLATE = "StartBrowserAgent"

class StartBrowserAgent(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val browserService = nodeContext.browserAgentServiceClient.service()

        val extendSystemPrompt =
            TemplateEngine.render(PROMPT_TEMPLATE) {
                listOf(
                    "personaDescription" to aggregate.inputs.persona.description,
                    "personaTraits" to aggregate.inputs.persona.traitsList.joinToString(", "),
                )
            }

        val sessionId =
            browserService.startAgent(
                agentOptions =
                    BrowserAgentService.AgentOptions(
                        initialUrl = aggregate.inputs.initialUrl,
                        extendSystemPrompt = extendSystemPrompt,
                    ),
                sensitiveCredentials = emptyList(),
            )

        return listOf(
            scenarioRunnerEvent {
                this.browserAgentStarted = browserAgentStarted { this.sessionId = sessionId }
            }
        )
    }
}
