package metisloop.tests.integration.flows

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import metisloop.services.flow.api.observer.FlowEventsObserver
import metisloop.test.shared.createDbConfigStore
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

    @Test
    fun testMultipleObjectivesRegressionInputs() = testSafely { testHarness ->
        val dbCredentials = testHarness.startDatabase()

        testHarness.startFlowService(
            metisloop.test.shared.FLOW_SERVICE_PORT,
            createDbConfigStore(dbCredentials),
        )

        testHarness.startMockModelService()

        testHarness.startMockBrowserUseService()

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

        flowObserver.awaitEvent { it.hasScenarioCompleted() }

        val flowEvents = flowObserver.flowEvents()

        assertEquals(28, flowEvents.size)

        // Regression scenario started
        assertTrue { flowEvents[0].hasRegressionScenarioStarted() }

        // Browser agent started
        assertTrue { flowEvents[1].hasBrowserAgentStarted() }

        // First objective (2 steps) - all steps prepared, then all steps execute
        assertTrue { flowEvents[2].hasObjectiveStarted() }
        assertTrue { flowEvents[3].hasStepPrepared() } // step 1 prepared
        assertTrue { flowEvents[4].hasStepPrepared() } // step 2 prepared
        assertTrue { flowEvents[5].hasStepStarted() } // step 1 started
        assertTrue { flowEvents[6].hasBrowserAgentRunCompleted() } // step 1 browser run completed
        assertTrue { flowEvents[7].hasStepCompleted() } // step 1 completed
        assertTrue { flowEvents[8].hasStepStarted() } // step 2 started
        assertTrue { flowEvents[9].hasBrowserAgentRunCompleted() } // step 2 browser run completed
        assertTrue { flowEvents[10].hasStepCompleted() } // step 2 completed
        assertTrue { flowEvents[11].hasObjectiveCompleted() } // objective completed

        // Second objective (3 steps) - all steps prepared, then all steps execute
        assertTrue { flowEvents[12].hasObjectiveStarted() }
        assertTrue { flowEvents[13].hasStepPrepared() } // step 1 prepared
        assertTrue { flowEvents[14].hasStepPrepared() } // step 2 prepared
        assertTrue { flowEvents[15].hasStepPrepared() } // step 3 prepared
        assertTrue { flowEvents[16].hasStepStarted() } // step 1 started
        assertTrue { flowEvents[17].hasBrowserAgentRunCompleted() } // step 1 browser run completed
        assertTrue { flowEvents[18].hasStepCompleted() } // step 1 completed
        assertTrue { flowEvents[19].hasStepStarted() } // step 2 started
        assertTrue { flowEvents[20].hasBrowserAgentRunCompleted() } // step 2 browser run completed
        assertTrue { flowEvents[21].hasStepCompleted() } // step 2 completed
        assertTrue { flowEvents[22].hasStepStarted() } // step 3 started
        assertTrue { flowEvents[23].hasBrowserAgentRunCompleted() } // step 3 browser run completed
        assertTrue { flowEvents[24].hasStepCompleted() } // step 3 completed
        assertTrue { flowEvents[25].hasObjectiveCompleted() } // objective completed

        // Browser agent stopped
        assertTrue { flowEvents[26].hasBrowserAgentStopped() }

        // Scenario completed
        assertTrue { flowEvents[27].hasScenarioCompleted() }
    }

    private fun createObjective(id: String, goal: String, stepCount: Int) =
        regressionInputObjective {
            this.objective = inputObjective {
                this.id = id
                this.goal = goal
                this.assertion = "Expected result for $goal"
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
}
