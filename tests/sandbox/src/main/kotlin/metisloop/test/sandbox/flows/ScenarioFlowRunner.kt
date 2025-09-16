package metisloop.test.sandbox.flows

import metisloop.test.shared.testSafely
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.ScenarioRunnerDomain
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.exploratoryInput
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputPersona
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerInput

fun main() = testSafely { harness ->
    FlowRunner(
            harness,
            FlowName.SCENARIO_RUNNER_V1,
            flowInput =
                scenarioRunnerInput {
                    this.exploratoryInput = exploratoryInput {
                        this.objectives.addAll(
                            listOf(
                                inputObjective {
                                    id = "1234"
                                    goal = "User can successfully login to the application"
                                    assertion = "Login page displays welcome message"
                                }
                            )
                        )
                        persona = inputPersona {
                            description = "A tech-savvy project manager"
                            traits.addAll(listOf("curious", "detail-oriented"))
                        }
                    }
                },
            flowDomain = ScenarioRunnerDomain(),
            flowUserInput = null,
        )
        .start()
}
