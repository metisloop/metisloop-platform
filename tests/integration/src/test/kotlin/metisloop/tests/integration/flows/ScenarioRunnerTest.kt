package metisloop.tests.integration.flows

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import metisloop.test.shared.testSafely
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInputKt.RegressionInputKt.RegressionObjectiveKt.regressionStep
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInputKt.RegressionInputKt.objective
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInputKt.RegressionInputKt.regressionObjective
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInputKt.regressionInput
import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerInputKt.runnerPersona
import metisloop.workflows.flows.scenariorunner.domain.scenarioRunnerInput
import org.junit.jupiter.api.Test

class ScenarioRunnerTest {

    @Test
    fun testRegressionInputs() = testSafely { testHarness ->
        testHarness.startFlowService()

        testHarness.startMockModelService()

        val flowService = testHarness.createFlowServiceClient().service()

        val flowObserver = FlowObserver(ScenarioRunnerEvent.parser())

        flowService.createAndRunFlow(
            FlowName.SCENARIO_RUNNER_V1,
            scenarioRunnerInput {
                this.regressionInput = regressionInput {
                    this.objectives.add(
                        regressionObjective {
                            this.objective = objective {
                                this.id = "objective 1"
                                this.description = "Improve user engagement on the mobile app"
                            }
                            this.steps.add(
                                regressionStep {
                                    this.id = "step1"
                                    this.description = "Analyze current user engagement metrics"
                                }
                            )
                        }
                    )
                    this.persona = runnerPersona {
                        this.description = "A tech-savvy project manager"
                        this.traits.addAll(listOf("curious", "detail-oriented"))
                    }
                }
            },
            flowObserver.observe(),
        )

        flowObserver.awaitFinish(1000)

        val flowEvents = flowObserver.flowEvents()
        assertEquals(7, flowEvents.size)
        assertTrue { flowEvents[0].hasFlowStarted() }
        assertTrue { flowEvents[1].hasObjectiveStarted() }
        assertTrue { flowEvents[2].hasStepPrepared() }
        assertTrue { flowEvents[3].hasStepStarted() }
        assertTrue { flowEvents[4].hasStepCompleted() }
        assertTrue { flowEvents[5].hasObjectiveCompleted() }
        assertTrue { flowEvents[6].hasFlowCompleted() }
    }
}
