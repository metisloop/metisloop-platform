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

        // With the new agent streaming flow, the event structure is:
        // 1. RegressionScenarioStarted
        // 2. BrowserAgentStarted
        // 3. ObjectiveStarted (first)
        // 4. AgentRunStarted
        // 5-N. StepStarted/StepCompleted pairs from agent progress events
        // N+1. AgentRunStopped
        // N+2. ObjectiveCompleted
        // Repeat for second objective...
        // Final: BrowserAgentStopped, ScenarioCompleted

        // Note: Event count will vary based on agent progress events
        assertTrue("Should have at least base events") { flowEvents.size >= 10 }

        var eventIndex = 0

        // Regression scenario started
        assertTrue { flowEvents[eventIndex++].hasRegressionScenarioStarted() }

        // Browser agent started
        assertTrue { flowEvents[eventIndex++].hasBrowserAgentStarted() }

        // First objective
        assertTrue { flowEvents[eventIndex++].hasObjectiveStarted() }
        assertTrue { flowEvents[eventIndex++].hasAgentRunStarted() }

        // Find AgentRunStopped for first objective (skip step events)
        while (eventIndex < flowEvents.size && !flowEvents[eventIndex].hasAgentRunStopped()) {
            val event = flowEvents[eventIndex]
            assertTrue("Event should be step-related") {
                event.hasStepStarted() || event.hasStepCompleted()
            }
            eventIndex++
        }
        assertTrue("Should find AgentRunStopped") { flowEvents[eventIndex++].hasAgentRunStopped() }
        assertTrue("Should complete first objective") {
            flowEvents[eventIndex++].hasObjectiveCompleted()
        }

        // Second objective
        assertTrue { flowEvents[eventIndex++].hasObjectiveStarted() }
        assertTrue { flowEvents[eventIndex++].hasAgentRunStarted() }

        // Find AgentRunStopped for second objective (skip step events)
        while (eventIndex < flowEvents.size && !flowEvents[eventIndex].hasAgentRunStopped()) {
            val event = flowEvents[eventIndex]
            assertTrue("Event should be step-related") {
                event.hasStepStarted() || event.hasStepCompleted()
            }
            eventIndex++
        }
        assertTrue("Should find AgentRunStopped") { flowEvents[eventIndex++].hasAgentRunStopped() }
        assertTrue("Should complete second objective") {
            flowEvents[eventIndex++].hasObjectiveCompleted()
        }

        // Final events
        assertTrue { flowEvents[eventIndex++].hasBrowserAgentStopped() }
        assertTrue { flowEvents[eventIndex++].hasScenarioCompleted() }

        // Should have consumed all events
        assertEquals(flowEvents.size, eventIndex)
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
