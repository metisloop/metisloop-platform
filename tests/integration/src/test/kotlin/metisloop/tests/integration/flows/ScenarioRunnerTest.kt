package metisloop.tests.integration.flows

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import metisloop.services.flow.api.observer.FlowEventsObserver
import metisloop.services.model.api.SubmitGenerationResponseKt.chatResponse
import metisloop.shared.lib.ext.toJsonStruct
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputPersona
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.scenarioInput
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerInput
import org.junit.jupiter.api.Test

class ScenarioRunnerTest {

    data class ThinkingResponse(val thinking: String)

    @Test
    fun testScenarioRunner() = testSafely { testHarness ->
        val dbCredentials = testHarness.startDatabase()

        testHarness.startFlowService(
            metisloop.test.shared.FLOW_SERVICE_PORT,
            createDbConfigStore(dbCredentials),
        )

        testHarness.startMockModelService(
            chatGenerator = {
                chatResponse {
                    this.jsonResponse =
                        ThinkingResponse(
                                thinking =
                                    "I'm ready to tackle these objectives with my strong attention to detail and high curiosity."
                            )
                            .toJsonStruct()
                }
            }
        )

        testHarness.startMockBrowserAgentService()

        val flowService = testHarness.createFlowServiceClient().service()

        val flowObserver = FlowEventsObserver(ScenarioRunnerEvent.parser())

        flowService.createAndRunFlow(
            FlowName.SCENARIO_RUNNER_V1,
            scenarioRunnerInput {
                this.scenarioInput = scenarioInput {
                    this.objectives.add(
                        createObjective("objective_1", "Optimize database performance")
                    )
                    this.objectives.add(
                        createObjective("objective_2", "Enhance user interface responsiveness")
                    )
                    this.persona = createPersona()
                    this.initialUrl = "https://example.com"
                    this.name = "Test Scenario"
                    this.description = "A test scenario for scenario runner"
                }
            },
            flowObserver.observe(),
        )

        flowObserver.awaitEvent(15.seconds) { it.hasScenarioPassed() }

        val flowEvents = flowObserver.flowEvents()

        // With the simplified workflow, the event structure is:
        // 1. ScenarioStarted
        // 2. PersonaScenarioThinking (new!)
        // 3. ObjectiveStarted (first)
        // 4-N. StepStarted/StepCompleted pairs from agent progress events
        // N+1. ObjectiveCompleted
        // Repeat for second objective...
        // Final: ScenarioPassed

        // Note: Event count will vary based on agent progress events
        assertTrue("Should have at least base events") { flowEvents.size >= 7 }

        var eventIndex = 0

        // Scenario started
        assertTrue { flowEvents[eventIndex++].hasScenarioStarted() }

        // Persona scenario thinking
        assertTrue { flowEvents[eventIndex++].hasPersonaScenarioThinking() }

        // First objective
        assertTrue { flowEvents[eventIndex++].hasObjectiveStarted() }

        assertTrue { flowEvents[eventIndex++].hasPersonaObjectiveThinking() }

        // Find ObjectiveCompleted for first objective (skip step events)
        while (eventIndex < flowEvents.size && !flowEvents[eventIndex].hasObjectiveCompleted()) {
            val event = flowEvents[eventIndex]
            assertTrue("Event should be step-related") {
                event.hasStepStarted() || event.hasStepCompleted()
            }
            eventIndex++
        }
        assertTrue("Should complete first objective") {
            flowEvents[eventIndex++].hasObjectiveCompleted()
        }

        // Second objective
        assertTrue { flowEvents[eventIndex++].hasObjectiveStarted() }

        assertTrue { flowEvents[eventIndex++].hasPersonaObjectiveThinking() }

        // Find ObjectiveCompleted for second objective (skip step events)
        while (eventIndex < flowEvents.size && !flowEvents[eventIndex].hasObjectiveCompleted()) {
            val event = flowEvents[eventIndex]
            assertTrue("Event should be step-related") {
                event.hasStepStarted() || event.hasStepCompleted()
            }
            eventIndex++
        }
        assertTrue("Should complete second objective") {
            flowEvents[eventIndex++].hasObjectiveCompleted()
        }

        // Final events
        assertTrue { flowEvents[eventIndex++].hasScenarioPassed() }

        // Should have consumed all events
        assertEquals(flowEvents.size, eventIndex)
    }

    private fun createObjective(id: String, goal: String) = inputObjective {
        this.id = id
        this.goal = goal
        this.assertion = "Expected result for $goal"
    }

    private fun createPersona() = inputPersona {
        this.personaPrompt =
            """
            You are a Tech Manager - a tech-savvy project manager.

            Your behavioral traits:
            - Curiosity: 85/100 - You are highly curious about new features
            - Detail-oriented: 90/100 - You pay strong attention to details
        """
                .trimIndent()
    }
}
