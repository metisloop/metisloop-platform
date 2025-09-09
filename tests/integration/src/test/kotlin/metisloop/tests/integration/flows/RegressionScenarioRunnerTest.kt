package metisloop.tests.integration.flows

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import metisloop.services.flow.api.observer.FlowEventsObserver
import metisloop.test.shared.testSafely
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.RegressionInputKt.RegressionInputObjectiveKt.regressionInputStep
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.RegressionInputKt.regressionInputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputPersona
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.regressionInput
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerInput
import org.junit.jupiter.api.Test

class RegressionScenarioRunnerTest {

    private fun createObjective(id: String, description: String, stepCount: Int) =
        regressionInputObjective {
            this.objective = inputObjective {
                this.id = id
                this.description = description
                this.expectation = "Expected result for $description"
            }
            repeat(stepCount) { stepIndex ->
                this.steps.add(
                    regressionInputStep {
                        this.id = "step${stepIndex + 1}"
                        this.name = "Step ${stepIndex + 1}"
                        this.description = "Step ${stepIndex + 1} for $id"
                    }
                )
            }
        }

    private fun createPersona() = inputPersona {
        this.description = "A tech-savvy project manager"
        this.traits.addAll(listOf("curious", "detail-oriented"))
    }

    @Test
    fun testSimpleRegressionInputs() = testSafely { testHarness ->
        testHarness.startFlowService()

        testHarness.startMockModelService()

        val flowService = testHarness.createFlowServiceClient().service()

        val flowObserver = FlowEventsObserver(ScenarioRunnerEvent.parser())

        flowService.createAndRunFlow(
            FlowName.SCENARIO_RUNNER_V1,
            scenarioRunnerInput {
                this.regressionInput = regressionInput {
                    this.objectives.add(
                        createObjective(
                            "objective 1",
                            "Improve user engagement on the mobile app",
                            1,
                        )
                    )
                    this.persona = createPersona()
                }
            },
            flowObserver.observe(),
        )

        flowObserver.awaitFinish(1.seconds)

        val flowEvents = flowObserver.flowEvents()
        assertEquals(7, flowEvents.size)
        // Regression scenario started
        assertTrue { flowEvents[0].hasRegressionScenarioStarted() }

        // First objective (1 steps)
        assertTrue { flowEvents[1].hasObjectiveStarted() }
        assertTrue { flowEvents[2].hasStepPrepared() }
        assertTrue { flowEvents[3].hasStepStarted() }
        assertTrue { flowEvents[4].hasStepCompleted() }
        assertTrue { flowEvents[5].hasObjectiveCompleted() }

        // Scenario completed
        assertTrue { flowEvents[6].hasScenarioCompleted() }
    }

    @Test
    fun testMultipleObjectivesRegressionInputs() = testSafely { testHarness ->
        testHarness.startFlowService()

        testHarness.startMockModelService()

        val flowService = testHarness.createFlowServiceClient().service()

        val flowObserver = FlowEventsObserver(ScenarioRunnerEvent.parser())

        flowService.createAndRunFlow(
            FlowName.SCENARIO_RUNNER_V1,
            scenarioRunnerInput {
                this.regressionInput = regressionInput {
                    this.objectives.add(
                        createObjective("objective_1", "Optimize database performance", 2)
                    )
                    this.objectives.add(
                        createObjective("objective_2", "Enhance user interface responsiveness", 3)
                    )
                    this.persona = createPersona()
                }
            },
            flowObserver.observe(),
        )

        flowObserver.awaitFinish(1.seconds)

        val flowEvents = flowObserver.flowEvents()

        assertEquals(21, flowEvents.size)

        // Regression scenario started
        assertTrue { flowEvents[0].hasRegressionScenarioStarted() }

        // First objective (2 steps) - all steps prepared, then all steps execute
        assertTrue { flowEvents[1].hasObjectiveStarted() }
        assertTrue { flowEvents[2].hasStepPrepared() } // step 1 prepared
        assertTrue { flowEvents[3].hasStepPrepared() } // step 2 prepared
        assertTrue { flowEvents[4].hasStepStarted() } // step 1 started
        assertTrue { flowEvents[5].hasStepCompleted() } // step 1 completed
        assertTrue { flowEvents[6].hasStepStarted() } // step 2 started
        assertTrue { flowEvents[7].hasStepCompleted() } // step 2 completed
        assertTrue { flowEvents[8].hasObjectiveCompleted() } // objective completed

        // Second objective (3 steps) - all steps prepared, then all steps execute
        assertTrue { flowEvents[9].hasObjectiveStarted() }
        assertTrue { flowEvents[10].hasStepPrepared() } // step 1 prepared
        assertTrue { flowEvents[11].hasStepPrepared() } // step 2 prepared
        assertTrue { flowEvents[12].hasStepPrepared() } // step 3 prepared
        assertTrue { flowEvents[13].hasStepStarted() } // step 1 started
        assertTrue { flowEvents[14].hasStepCompleted() } // step 1 completed
        assertTrue { flowEvents[15].hasStepStarted() } // step 2 started
        assertTrue { flowEvents[16].hasStepCompleted() } // step 2 completed
        assertTrue { flowEvents[17].hasStepStarted() } // step 3 started
        assertTrue { flowEvents[18].hasStepCompleted() } // step 3 completed
        assertTrue { flowEvents[19].hasObjectiveCompleted() } // objective completed

        // Scenario completed
        assertTrue { flowEvents[20].hasScenarioCompleted() }
    }
}
