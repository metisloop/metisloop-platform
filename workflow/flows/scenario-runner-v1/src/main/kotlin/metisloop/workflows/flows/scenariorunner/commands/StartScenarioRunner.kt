package metisloop.workflows.flows.scenariorunner.commands

import metisloop.services.browseragent.api.client.BrowserAgentService
import metisloop.shared.lib.model.ModelSelection
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.scenarioObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.scenarioStarted

class StartScenarioRunner(private val nodeContext: NodeContext) :
    StartNodeVerticle<ScenarioRunnerInput, ScenarioRunnerEvent>() {

    companion object {
        private const val PERSONA_SYSTEM_OVERRIDE_TEMPLATE = "browser_agent_persona_system.peb"
        private const val PERSONA_USER_PROMPT_TEMPLATE = "browser_agent_persona_instructions.peb"
    }

    override fun onStart(input: ScenarioRunnerInput): List<ScenarioRunnerEvent> = buildList {
        when {
            input.hasScenarioInput() -> {
                val (objectives, persona) = input.extractScenarioInputs()

                // Start browser agent session
                val browserService = nodeContext.browserAgentServiceClient.service()
                val (systemModelSelection, systemOverridePrompt) =
                    nodeContext.modelTemplateResolver.resolveTemplate(
                        PERSONA_SYSTEM_OVERRIDE_TEMPLATE,
                        emptyMap(),
                    )
                val (stepModelSelection, extendUserPrompt) =
                    nodeContext.modelTemplateResolver.resolveTemplate(
                        PERSONA_USER_PROMPT_TEMPLATE,
                        mapOf(
                            "persona_name" to input.scenarioInput.persona.name,
                            "persona_description" to input.scenarioInput.persona.description,
                            "persona_weights" to input.scenarioInput.persona.weightsList,
                            "persona_attributes" to input.scenarioInput.persona.attributesList,
                        ),
                    )

                val selectedModelSelection =
                    when {
                        systemModelSelection != ModelSelection.DEFAULT -> systemModelSelection
                        stepModelSelection != ModelSelection.DEFAULT -> stepModelSelection
                        else -> ModelSelection.DEFAULT
                    }

                val sessionId =
                    browserService.startAgent(
                        agentOptions =
                            BrowserAgentService.AgentOptions(
                                modelProvider = selectedModelSelection.vendor,
                                modelName = selectedModelSelection.name,
                                initialUrl = input.scenarioInput.initialUrl,
                                overrideSystemPrompt = systemOverridePrompt,
                                extendStepPrompt = extendUserPrompt,
                                maxRunSteps = 10,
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
            this.name = persona.name
            this.description = persona.description
            this.weights.addAll(
                persona.weightsList.map { weight ->
                    ScenarioRunnerEventKt.personaWeight {
                        this.name = weight.name
                        this.description = weight.description
                        this.weight = weight.weight
                    }
                }
            )
            this.attributes.addAll(
                persona.attributesList.map { attribute ->
                    ScenarioRunnerEventKt.attribute {
                        this.attribute = attribute.attribute
                        this.weight = attribute.weight
                    }
                }
            )
        }
}
