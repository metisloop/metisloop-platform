package metisloop.test.sandbox.flows

import metisloop.test.shared.testSafely
import metisloop.workflow.flows.shared.lib.FlowName
import metisloop.workflows.flows.scenariorunner.ScenarioRunnerDomain
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInputKt.exploratoryInput
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInputKt.objective
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInputKt.scenarioPersona
import metisloop.workflows.flows.scenariorunner.domain.scenarioRunnerInput

fun main() = testSafely {
    FlowRunner(
            it,
            FlowName.SCENARIO_RUNNER_V1,
            flowInput =
                scenarioRunnerInput {
                    this.exploratoryInput = exploratoryInput {
                        this.objectives.addAll(
                            listOf(
                                objective {
                                    this.id = "1234"
                                    this.description =
                                        "User can successfully login to the application"
                                    this.validationTarget = "Login page displays welcome message"
                                }
                            )
                        )
                        this.persona = scenarioPersona {
                            this.description = "A tech-savvy project manager"
                            this.traits.addAll(listOf("curious", "detail-oriented"))
                        }
                    }
                },
            flowDomain = ScenarioRunnerDomain(),
            flowUserInput = null,
        )
        .start()
}
