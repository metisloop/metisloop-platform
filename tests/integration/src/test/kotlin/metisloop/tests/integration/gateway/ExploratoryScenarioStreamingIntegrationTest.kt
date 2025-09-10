package metisloop.tests.integration.gateway

import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import metisloop.gateways.metis.api.ScenarioType
import metisloop.gateways.metis.api.createScenarioRequest
import metisloop.gateways.metis.api.runScenarioRequest
import metisloop.gateways.metis.api.streamScenarioRunRequest
import metisloop.services.model.api.SubmitGenerationResponseKt.chatResponse
import metisloop.shared.lib.ext.toJsonStruct
import metisloop.shared.proto.ext.requireSuccess
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely
import metisloop.workflow.flows.prompt.template.Step
import metisloop.workflow.flows.prompt.template.StepsResponse
import org.junit.jupiter.api.Test

class ExploratoryScenarioStreamingIntegrationTest {

    @Test
    fun `should successfully stream exploratory scenario run events`() = testSafely { testHarness ->
        // Setup: Start all required services
        val dbCredentials = testHarness.startDatabase()

        testHarness.startFlowService()

        testHarness.startPersonaService(
            metisloop.test.shared.PERSONA_SERVICE_PORT,
            createDbConfigStore(dbCredentials),
        )

        testHarness.startScenarioService(
            metisloop.test.shared.SCENARIO_SERVICE_PORT,
            createDbConfigStore(dbCredentials),
        )

        testHarness.startMockModelService(
            chatGenerator = {
                chatResponse {
                    val steps =
                        listOf(
                            Step("navigate", "Navigate to login page"),
                            Step("enter_credentials", "Enter username and password"),
                            Step("click_login", "Click login button"),
                            Step("verify_dashboard", "Verify dashboard is displayed"),
                        )
                    val response = StepsResponse(steps)
                    this.jsonResponse = response.toJsonStruct()
                }
            }
        )

        testHarness.startMetisGateway()

        val gatewayClient = testHarness.createMetisGatewayClient()

        // Create a persona for the scenario
        val personaResponse =
            gatewayClient.createPersona(
                metisloop.gateways.metis.api.createPersonaRequest {
                    this.name = "Exploratory Tester"
                    this.role = "QA Engineer"
                    this.traits.add(metisloop.gateways.metis.api.Trait.TRAIT_TECH_SAVVY)
                }
            )

        personaResponse.status.requireSuccess("Create Persona failed")
        val personaId = personaResponse.persona.id

        // Create an exploratory scenario
        val createResponse =
            gatewayClient.createScenario(
                createScenarioRequest {
                    this.name = "Exploratory Login Test"
                    this.description = "Explore login functionality with different approaches"
                    this.personaId = personaId
                    this.initialUrl = "https://example.com/login"
                    this.scenarioType = ScenarioType.SCENARIO_TYPE_EXPLORATORY
                    this.objectives.add(
                        metisloop.gateways.metis.api.CreateScenarioRequest.Objective.newBuilder()
                            .setGoal("Explore login page interactions")
                            .setExpectation(
                                "User should be able to interact with all login elements"
                            )
                            .build()
                    )
                    this.objectives.add(
                        metisloop.gateways.metis.api.CreateScenarioRequest.Objective.newBuilder()
                            .setGoal("Test login with different credential combinations")
                            .setExpectation(
                                "System should handle various input scenarios appropriately"
                            )
                            .build()
                    )
                }
            )

        createResponse.status.requireSuccess("Create Scenario failed")
        val scenarioId = createResponse.id

        // Run the scenario
        val runResponse =
            gatewayClient.runScenario(runScenarioRequest { this.scenarioId = scenarioId })

        runResponse.status.requireSuccess("Run Scenario failed")
        val runId = runResponse.id

        // Stream scenario run events
        val collectedEvents = mutableListOf<metisloop.gateways.metis.api.ScenarioRunEvents>()
        var scenarioStarted = false
        var scenarioCompleted = false
        var objectivesStarted = 0
        var objectivesCompleted = 0
        var stepsGenerated = 0
        var stepsExecuted = 0

        runBlocking {
            withTimeout(2.minutes) {
                withContext(Dispatchers.IO) {
                    val eventIterator =
                        gatewayClient.streamScenarioRun(
                            streamScenarioRunRequest { this.runId = runId }
                        )

                    for (event in eventIterator) {
                        collectedEvents.add(event)

                        when (event.eventCase) {
                            metisloop.gateways.metis.api.ScenarioRunEvents.EventCase
                                .SCENARIO_RUN_STARTED -> {
                                scenarioStarted = true
                                assertEquals(runId, event.scenarioRunStarted.runId)
                                assertEquals(scenarioId, event.scenarioRunStarted.scenarioId)
                                assertTrue(event.scenarioRunStarted.hasStartedAt())
                            }

                            metisloop.gateways.metis.api.ScenarioRunEvents.EventCase
                                .OBJECTIVE_STARTED -> {
                                objectivesStarted++
                                assertNotNull(event.objectiveStarted.objectiveId)
                                assertTrue(event.objectiveStarted.goal.isNotEmpty())
                                assertTrue(event.objectiveStarted.hasStartedAt())
                            }

                            metisloop.gateways.metis.api.ScenarioRunEvents.EventCase
                                .STEP_GENERATED -> {
                                stepsGenerated++
                                assertNotNull(event.stepGenerated.objectiveId)
                                assertTrue(event.stepGenerated.stepNumber > 0)
                                assertTrue(event.stepGenerated.description.isNotEmpty())
                                assertTrue(event.stepGenerated.hasGeneratedAt())
                            }

                            metisloop.gateways.metis.api.ScenarioRunEvents.EventCase
                                .STEP_EXECUTED -> {
                                stepsExecuted++
                                assertNotNull(event.stepExecuted.objectiveId)
                                assertTrue(event.stepExecuted.stepNumber > 0)
                                assertTrue(event.stepExecuted.description.isNotEmpty())
                                assertTrue(event.stepExecuted.hasExecutedAt())
                                assertTrue(event.stepExecuted.hasAssets())
                            }

                            metisloop.gateways.metis.api.ScenarioRunEvents.EventCase
                                .OBJECTIVE_COMPLETED -> {
                                objectivesCompleted++
                                assertNotNull(event.objectiveCompleted.objectiveId)
                                assertTrue(event.objectiveCompleted.hasCompletedAt())
                            }

                            metisloop.gateways.metis.api.ScenarioRunEvents.EventCase
                                .SCENARIO_RUN_COMPLETED -> {
                                scenarioCompleted = true
                                assertEquals(runId, event.scenarioRunCompleted.runId)
                                assertTrue(event.scenarioRunCompleted.hasCompletedAt())

                                break
                            }

                            else -> {
                                // Ignore other event types
                            }
                        }
                    }
                }
            }
        }

        // Verify the expected event flow occurred
        assertTrue(scenarioStarted, "Scenario should have started")
        assertTrue(scenarioCompleted, "Scenario should have completed")
        assertEquals(2, objectivesStarted, "Should have started 2 objectives")
        assertEquals(2, objectivesCompleted, "Should have completed 2 objectives")
        assertTrue(stepsGenerated > 0, "Should have generated some steps")
        assertTrue(stepsExecuted > 0, "Should have executed some steps")
        assertTrue(collectedEvents.isNotEmpty(), "Should have collected events")

        // Verify event sequence makes sense
        val eventTypes = collectedEvents.map { it.eventCase }
        val firstEvent = eventTypes.first()
        val lastEvent = eventTypes.last()

        assertEquals(
            metisloop.gateways.metis.api.ScenarioRunEvents.EventCase.SCENARIO_RUN_STARTED,
            firstEvent,
            "First event should be scenario started",
        )
        assertEquals(
            metisloop.gateways.metis.api.ScenarioRunEvents.EventCase.SCENARIO_RUN_COMPLETED,
            lastEvent,
            "Last event should be scenario completed",
        )
    }
}
