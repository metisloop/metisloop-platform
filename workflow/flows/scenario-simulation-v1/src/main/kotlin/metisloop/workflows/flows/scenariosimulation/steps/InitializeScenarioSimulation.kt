package metisloop.workflows.flows.scenariosimulation.steps

import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflows.flows.scenariosimulation.domain.*
import metisloop.workflows.flows.scenariosimulation.domain.ScenarioSimulationEventKt.flowStarted

class InitializeScenarioSimulation :
    StartNodeVerticle<ScenarioSimulationInput, ScenarioSimulationEvent>() {

    override fun onStart(input: ScenarioSimulationInput): List<ScenarioSimulationEvent> =
        buildList {
            when {
                input.hasInitializationInput() -> {
                    val initInput = input.initializationInput
                    add(
                        scenarioSimulationEvent {
                            this.flowStarted = flowStarted {
                                initInput.objectivesList.forEach { inputObj ->
                                    this.objectives.add(
                                        ScenarioSimulationEventKt.scenarioObjective {
                                            this.description = inputObj.description
                                            this.validationTarget = inputObj.validationTarget
                                        }
                                    )
                                }
                                this.persona =
                                    ScenarioSimulationEventKt.simulationPersona {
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
