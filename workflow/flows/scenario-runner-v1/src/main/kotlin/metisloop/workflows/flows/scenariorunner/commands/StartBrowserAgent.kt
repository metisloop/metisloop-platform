package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.client.BrowserAgentService
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.browserAgentStarted

class StartBrowserAgent(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val browserService = nodeContext.browserAgentServiceClient.service()

        val systemOverridePrompt =
            nodeContext.modelTemplateResolver.resolveTemplate(
                "persona_system_override.peb",
                emptyMap(),
            )

        val extendUserPrompt =
            nodeContext.modelTemplateResolver.resolveTemplate(
                "persona_user_prompt.peb",
                mapOf("persona_description" to aggregate.inputs.persona.description),
            )

        val sessionId =
            browserService.startAgent(
                agentOptions =
                    BrowserAgentService.AgentOptions(
                        initialUrl = aggregate.inputs.initialUrl,
                        overrideSystemPrompt = systemOverridePrompt,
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
