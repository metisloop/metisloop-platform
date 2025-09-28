package metisloop.test.sandbox.flows

import metisloop.test.shared.testSafely
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.ScenarioRunnerFlowDomain
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.attribute
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputPersona
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.personaWeight
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.scenarioInput
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerInput

fun main() = testSafely { harness ->
    val dbCredentials = harness.startDatabase()

    harness.startModelService()

    FlowRunner(
            harness,
            FlowName.SCENARIO_RUNNER_V1,
            flowInput =
                scenarioRunnerInput {
                    this.scenarioInput = scenarioInput {
                        this.initialUrl = "https://www.wikipedia.org/"
                        this.objectives.addAll(
                            listOf(
                                inputObjective {
                                    id = "1234"
                                    goal = "Find an article on the current president of America"
                                    assertion = "An article was displayed for Donald Trump"
                                }
                            )
                        )
                        persona = inputPersona {
                            name = "Tech Manager"
                            description = "A tech-savvy project manager"
                            weights.add(
                                personaWeight {
                                    name = "curiosity"
                                    description = "how curious they are about new features"
                                    weight = 85
                                }
                            )
                            attributes.add(
                                attribute {
                                    attribute = "detail-oriented"
                                    weight = 90
                                }
                            )
                        }
                    }
                },
            flowDomain = ScenarioRunnerFlowDomain(),
            flowUserInput = null,
        )
        .start(dbCredentials)
}
