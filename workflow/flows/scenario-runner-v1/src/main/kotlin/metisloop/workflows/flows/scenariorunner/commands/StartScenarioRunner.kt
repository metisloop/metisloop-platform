package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.client.BrowserAgentService
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.scenarioObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.scenarioStarted

class StartScenarioRunner(private val nodeContext: NodeContext) :
    StartNodeVerticle<ScenarioRunnerInput, ScenarioRunnerEvent>() {

    override fun onStart(input: ScenarioRunnerInput): List<ScenarioRunnerEvent> = buildList {
        when {
            input.hasScenarioInput() -> {
                val (objectives, persona) = input.extractScenarioInputs()

                // Start browser agent session
                val browserService = nodeContext.browserAgentServiceClient.service()
                val systemOverridePrompt =
                    nodeContext.modelTemplateResolver.resolveTemplate(
                        "persona_system_override.peb",
                        emptyMap(),
                    )
                val extendUserPrompt =
                    nodeContext.modelTemplateResolver.resolveTemplate(
                        "persona_user_prompt.peb",
                        mapOf("persona_description" to input.scenarioInput.persona.description),
                    )

                val sessionId =
                    browserService.startAgent(
                        agentOptions =
                            BrowserAgentService.AgentOptions(
                                initialUrl = input.scenarioInput.initialUrl,
                                overrideSystemPrompt = systemOverridePrompt,
                                extendedUserPrompt = extendUserPrompt,
                            ),
                        sensitiveCredentials = emptyList(),
                    )

                add(
                    scenarioRunnerEvent {
                        scenarioStarted = scenarioStarted {
                            this.persona = persona
                            this.objectives.addAll(objectives)
                            this.initialUrl = input.scenarioInput.initialUrl
                            this.sessionId = sessionId
                        }
                    }
                )
            }
            else -> error("ScenarioInput must be provided")
        }
    }

    private fun ScenarioRunnerInput.extractScenarioInputs():
        Pair<List<ScenarioRunnerEvent.ScenarioObjective>, ScenarioRunnerEvent.ScenarioPersona> =
        scenarioInput.let {
            createScenarioObjectives(it.objectivesList) to createPersona(it.persona)
        }

    private fun createScenarioObjectives(objectives: List<ScenarioRunnerInput.InputObjective>) =
        objectives.map { inputObj ->
            scenarioObjective {
                this.id = inputObj.id
                this.goal = inputObj.goal
                this.assertion = inputObj.assertion
            }
        }

    private fun createPersona(
        persona: ScenarioRunnerInput.InputPersona
    ): ScenarioRunnerEvent.ScenarioPersona =
        ScenarioRunnerEventKt.scenarioPersona {
            this.description = persona.description
            this.traits.addAll(persona.traitsList)
        }
}
