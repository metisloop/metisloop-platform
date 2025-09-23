package metisloop.workflows.flows.scenariorunner.commands

import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflows.flows.scenariorunner.v1.*
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.exploratoryScenarioStarted
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEventKt.scenarioObjective

class StartScenarioRunner : StartNodeVerticle<ScenarioRunnerInput, ScenarioRunnerEvent>() {

    override fun onStart(input: ScenarioRunnerInput): List<ScenarioRunnerEvent> = buildList {
        when {
            input.hasExploratoryInput() -> {
                val (objectives, persona) = input.extractExploratoryInputs()
                add(
                    scenarioRunnerEvent {
                        exploratoryScenarioStarted = exploratoryScenarioStarted {
                            this.persona = persona
                            this.objectives.addAll(objectives)
                            this.initialUrl = input.exploratoryInput.initialUrl
                        }
                    }
                )
            }
            else -> error("ExploratoryInput must be provided")
        }
    }

    private fun ScenarioRunnerInput.extractExploratoryInputs():
        Pair<List<ScenarioRunnerEvent.ScenarioObjective>, ScenarioRunnerEvent.ScenarioPersona> =
        exploratoryInput.let {
            createExploratoryObjectives(it.objectivesList) to createPersona(it.persona)
        }

    private fun createExploratoryObjectives(objectives: List<ScenarioRunnerInput.InputObjective>) =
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
