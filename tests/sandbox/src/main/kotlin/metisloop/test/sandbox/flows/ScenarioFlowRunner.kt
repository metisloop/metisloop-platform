package metisloop.test.sandbox.flows

import metisloop.test.shared.testSafely
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariosimulation.ScenarioSimulationDomain
import metisloop.workflows.flows.scenariosimulation.domain.ScenarioSimulationInputKt.initializationInput
import metisloop.workflows.flows.scenariosimulation.domain.ScenarioSimulationInputKt.scenarioObjective
import metisloop.workflows.flows.scenariosimulation.domain.ScenarioSimulationInputKt.simulationPersona
import metisloop.workflows.flows.scenariosimulation.domain.scenarioSimulationInput

fun main() = testSafely {
    FlowRunner(
            it,
            FlowName.SCENARIO_SIMULATION_V1,
            flowInput =
                scenarioSimulationInput {
                    this.initializationInput = initializationInput {
                        this.objectives.addAll(
                            listOf(
                                scenarioObjective {
                                    this.description =
                                        "User can successfully login to the application"
                                    this.validationTarget = "Login page displays welcome message"
                                },
                                scenarioObjective {
                                    this.description = "User can navigate to dashboard"
                                    this.validationTarget = "Dashboard shows user statistics"
                                },
                            )
                        )
                        this.persona = simulationPersona {
                            this.description = "A tech-savvy project manager"
                            this.traits.addAll(
                                listOf(
                                    "curious",
                                    "detail-oriented",
                                    "tech-savvy",
                                    "methodical",
                                    "goal-focused",
                                )
                            )
                        }
                    }
                },
            flowDomain = ScenarioSimulationDomain(),
            flowUserInput = { input ->
                // No user input needed for simulation flow
                scenarioSimulationInput { this.initializationInput = initializationInput {} }
            },
        )
        .start()
}
