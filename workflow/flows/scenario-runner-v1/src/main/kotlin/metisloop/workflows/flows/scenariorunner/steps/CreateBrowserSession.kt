package metisloop.workflows.flows.scenariorunner.steps

import metisloop.services.browseruse.api.client.BrowserUseService
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.browserSessionCreated

class CreateBrowserSession(private val nodeContext: NodeContext) :
    StepNodeVerticle<ScenarioRunnerAggregate, ScenarioRunnerEvent>() {

    override fun onStep(aggregate: ScenarioRunnerAggregate): List<ScenarioRunnerEvent> {
        val browserService = nodeContext.browserUseServiceClient.service()

        val sessionId =
            browserService.createAgent(
                agentOptions =
                    BrowserUseService.AgentOptions(
                        initialUrl = aggregate.initialUrl,
                        extendSystemPrompt =
                            """
                    You are a scenario testing agent that will perform a series of steps to test website functionality.
                    Be extremely focused and direct in your actions.
                    Complete each step thoroughly before moving on.

                    Your persona: ${aggregate.persona.description}
                    Traits: ${aggregate.persona.traitsList.joinToString(", ")}
                """
                                .trimIndent(),
                    ),
                sensitiveCredentials = emptyList(),
            )

        return listOf(
            scenarioRunnerEvent {
                this.browserSessionCreated = browserSessionCreated { this.sessionId = sessionId }
            }
        )
    }
}
