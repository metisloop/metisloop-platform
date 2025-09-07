package metisloop.workflows.flows.scenariorunner.steps

import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflows.flows.scenariorunner.domain.*
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEventKt.flowStarted

class InitializeScenarioRunner : StartNodeVerticle<ScenarioRunnerInput, ScenarioRunnerEvent>() {

    override fun onStart(input: ScenarioRunnerInput): List<ScenarioRunnerEvent> = buildList {
        when {
            input.hasInitializationInput() -> {
                val initInput = input.initializationInput
                add(
                    scenarioRunnerEvent {
                        this.flowStarted = flowStarted {
                            initInput.objectivesList.forEach { inputObj ->
                                this.objectives.add(
                                    ScenarioRunnerEventKt.scenarioObjective {
                                        this.description = inputObj.description
                                        this.validationTarget = inputObj.validationTarget
                                    }
                                )
                            }
                            this.persona =
                                ScenarioRunnerEventKt.runnerPersona {
                                    this.description = initInput.persona.description
                                    this.traits.addAll(initInput.persona.traitsList)
                                }
                        }
                    }
                )
            }
        }
    }
}
