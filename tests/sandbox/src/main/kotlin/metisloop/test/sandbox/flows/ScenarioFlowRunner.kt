package metisloop.test.sandbox.flows

import metisloop.test.shared.testSafely
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.ScenarioRunnerDomain
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInputKt.initializationInput
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInputKt.runnerPersona
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInputKt.scenarioObjective
import metisloop.workflows.flows.scenariorunner.domain.scenarioRunnerInput

fun main() = testSafely {
    FlowRunner(
            it,
            FlowName.SCENARIO_RUNNER_V1,
            flowInput =
                scenarioRunnerInput {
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
                        this.persona = runnerPersona {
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
            flowDomain = ScenarioRunnerDomain(),
            flowUserInput = { input ->
                // No user input needed for simulation flow
                scenarioRunnerInput { this.initializationInput = initializationInput {} }
            },
        )
        .start()
}
