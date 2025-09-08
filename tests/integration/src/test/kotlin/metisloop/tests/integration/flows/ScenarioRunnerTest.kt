package metisloop.tests.integration.flows

import metisloop.services.flow.api.FlowRunEvent
import metisloop.shared.lib.verticle.observeSafely
import metisloop.test.shared.testSafely
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInputKt.regressionInput
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInputKt.runnerPersona
import metisloop.workflows.flows.scenariorunner.domain.scenarioRunnerInput
import org.junit.jupiter.api.Test

class ScenarioRunnerTest {

    @Test
    fun testRegressionInputs() = testSafely { testHarness ->
        testHarness.startFlowService()

        val flowService = testHarness.createFlowServiceClient().service()

        val observer =
            observeSafely<FlowRunEvent>(
                onNext = { streamEvent -> println(streamEvent) },
                onError = {},
                onComplete = {},
            )

        flowService.createAndRunFlow(
            FlowName.SCENARIO_RUNNER_V1,
            scenarioRunnerInput {
                this.regressionInput = regressionInput {
                    this.persona = runnerPersona {
                        this.description = "A tech-savvy project manager"
                        this.traits.addAll(listOf("curious", "detail-oriented"))
                    }
                }
            },
            observer,
        )
    }
}
