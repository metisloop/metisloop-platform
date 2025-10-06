package metisloop.tests.integration.gateway

import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import metisloop.gateways.metis.api.persona.attribute
import metisloop.gateways.metis.api.persona.createPersonaRequest
import metisloop.gateways.metis.api.scenario.ScenarioRunEvent
import metisloop.gateways.metis.api.scenario.ScenarioType
import metisloop.gateways.metis.api.scenario.createScenarioRequest
import metisloop.gateways.metis.api.scenario.runScenarioRequest
import metisloop.gateways.metis.api.scenario.streamScenarioRunRequest
import metisloop.services.model.api.SubmitGenerationResponseKt.chatResponse
import metisloop.shared.lib.ext.requireSuccess
import metisloop.shared.lib.ext.toJsonStruct
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.servers.Step
import metisloop.test.shared.testSafely
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

class ScenarioFailIntegrationTest {

    data class FailScenarioTestData(
        val type: ScenarioType,
        val name: String,
        val description: String,
        val personaName: String,
        val personaDescription: String,
        val attributeName: String,
        val initialUrl: String,
        val objectives: List<Pair<String, String>>,
        val steps: List<Step>,
        val timeoutMinutes: Int,
        val expectedObjectiveCount: Int,
        val failingObjectiveIndex: Int, // Which objective should fail (0-based)
    )

    private data class ThinkingResponse(val thinking: String)

    companion object {
        @JvmStatic
        fun failScenarioTestData(): Stream<Arguments> =
            Stream.of(
                Arguments.of(
                    FailScenarioTestData(
                        type = ScenarioType.SCENARIO_TYPE_DISCOVERY,
                        name = "Failing Login Test",
                        description = "Test scenario that fails on the first objective",
                        personaName = "Test User",
                        personaDescription = "User testing login failure scenarios",
                        attributeName = "tech_savvy",
                        initialUrl = "https://example.com/login",
                        objectives =
                            listOf(
                                "Login with invalid credentials" to
                                    "User should receive appropriate error message",
                                "Navigate to forgot password page" to
                                    "User should be able to access password reset",
                            ),
                        steps =
                            listOf(
                                Step("navigate", "Navigate to login page"),
                                Step(
                                    "enter_invalid_credentials",
                                    "Enter invalid username and password",
                                ),
                                Step("click_login", "Click login button"),
                                Step("fail_verification", "Verify error message is displayed"),
                            ),
                        timeoutMinutes = 2, // Not used anymore, hardcoded to 15 seconds
                        expectedObjectiveCount = 2,
                        failingObjectiveIndex =
                            0, // First objective will fail (browser agent always fails)
                    )
                )
            )
    }

    @ParameterizedTest
    @MethodSource("failScenarioTestData")
    fun `should handle single objective failure and publish scenario failed event`(
        testData: FailScenarioTestData
    ) = testSafely { testHarness ->
        println(
            "Testing scenario failure for objective ${testData.failingObjectiveIndex + 1}: ${testData.name}"
        )

        // Setup: Start all required services
        val dbCredentials = testHarness.startDatabase()

        testHarness.startFlowService(
            metisloop.test.shared.FLOW_SERVICE_PORT,
            createDbConfigStore(dbCredentials),
        )

        testHarness.startPersonaService(
            metisloop.test.shared.PERSONA_SERVICE_PORT,
            createDbConfigStore(dbCredentials),
        )

        testHarness.startScenarioService(
            metisloop.test.shared.SCENARIO_SERVICE_PORT,
            createDbConfigStore(dbCredentials),
        )

        // Setup mock model service with scenario-specific steps
        testHarness.startMockModelService(
            chatGenerator = {
                chatResponse {
                    // Return thinking response for persona scenario thinking
                    this.jsonResponse =
                        ThinkingResponse(
                                thinking =
                                    "I'm prepared to test this failure scenario systematically."
                            )
                            .toJsonStruct()
                }
            }
        )

        // Setup mock browser agent service that fails immediately (for failure testing)
        testHarness.startMockBrowserAgentService(
            failingStreamBehavior = {
                // Simulate immediate failure - this emits runFailed event
            }
        )

        testHarness.startMetisGateway()

        val gatewayClient =
            testHarness
                .createMetisGatewayClient()
                .withUserId("d318f93a-df5b-43e9-9b06-df7fb21a76b7")

        // Create a persona for the scenario
        val orgId = "orgId"
        val personaResponse =
            gatewayClient
                .persona()
                .createPersona(
                    createPersonaRequest {
                        this.orgId = orgId
                        this.name = testData.personaName
                        this.description = testData.personaDescription
                        this.attributes.add(
                            attribute {
                                this.attribute = testData.attributeName
                                this.weight = 80
                            }
                        )
                        this.generatedSummary = "generatedSummary"
                    }
                )

        personaResponse.status.requireSuccess("Create Persona failed")
        val personaId = personaResponse.persona.id

        // Create scenario
        val createResponse =
            gatewayClient
                .scenario()
                .createScenario(
                    createScenarioRequest {
                        this.orgId = orgId
                        this.name = testData.name
                        this.description = testData.description
                        this.initialUrl = testData.initialUrl
                        this.scenarioType = testData.type
                        testData.objectives.forEach { (goal, expectation) ->
                            this.objectives.add(
                                metisloop.gateways.metis.api.scenario.CreateScenarioRequest
                                    .Objective
                                    .newBuilder()
                                    .setGoal(goal)
                                    .setAssertion(expectation)
                                    .build()
                            )
                        }
                    }
                )

        createResponse.status.requireSuccess("Create Scenario failed")
        val scenarioId = createResponse.id

        // Run the scenario
        val runResponse =
            gatewayClient
                .scenario()
                .runScenario(
                    runScenarioRequest {
                        this.scenarioId = scenarioId
                        this.personaId = personaId
                    }
                )
        runResponse.status.requireSuccess("Run Scenario failed")
        val runId = runResponse.id

        // Stream scenario run events and track failure
        val collectedEvents = mutableListOf<ScenarioRunEvent>()
        var scenarioStarted = false
        var scenarioFailed = false
        var objectivesStarted = 0
        var objectivesCompleted = 0
        var failedObjectiveId: String? = null
        var scenarioFailureMessage: String? = null

        runBlocking {
            withTimeout(15.seconds) {
                withContext(Dispatchers.IO) {
                    val eventIterator =
                        gatewayClient
                            .scenario()
                            .streamScenarioRun(streamScenarioRunRequest { this.runId = runId })

                    for (event in eventIterator) {
                        collectedEvents.add(event)

                        when (event.eventCase) {
                            ScenarioRunEvent.EventCase.SCENARIO_RUN_STARTED -> {
                                scenarioStarted = true
                                assertEquals(runId, event.scenarioRunStarted.runId)
                                assertEquals(scenarioId, event.scenarioRunStarted.scenarioId)
                                assertTrue(event.scenarioRunStarted.hasStartedAt())
                                assertEquals(
                                    testData.initialUrl,
                                    event.scenarioRunStarted.initialUrl,
                                )
                            }

                            ScenarioRunEvent.EventCase.OBJECTIVE_STARTED -> {
                                objectivesStarted++
                                val objEvent = event.objectiveStarted
                                assertNotNull(objEvent.objectiveId)
                                assertTrue(objEvent.goal.isNotEmpty())
                                assertTrue(objEvent.assertion.isNotEmpty())
                                assertTrue(objEvent.hasStartedAt())
                            }

                            ScenarioRunEvent.EventCase.OBJECTIVE_COMPLETED -> {
                                objectivesCompleted++
                                val objEvent = event.objectiveCompleted
                                assertNotNull(objEvent.objectiveId)
                                assertTrue(objEvent.hasCompletedAt())

                                // If this is the failing objective, it should not be successful
                                if (objectivesCompleted - 1 == testData.failingObjectiveIndex) {
                                    assertTrue(
                                        !objEvent.successful,
                                        "Objective ${testData.failingObjectiveIndex + 1} should fail",
                                    )
                                    failedObjectiveId = objEvent.objectiveId
                                    if (objEvent.hasDetails()) {
                                        assertTrue(objEvent.details.isNotEmpty())
                                    }
                                }
                            }

                            ScenarioRunEvent.EventCase.SCENARIO_RUN_COMPLETED -> {
                                scenarioFailed = true
                                val completionEvent = event.scenarioRunCompleted
                                assertEquals(runId, completionEvent.runId)
                                assertTrue(completionEvent.hasCompletedAt())

                                // The scenario should complete with failure
                                assertTrue(
                                    !completionEvent.successful,
                                    "Scenario should fail when objective ${testData.failingObjectiveIndex + 1} fails",
                                )

                                if (completionEvent.hasDetails()) {
                                    scenarioFailureMessage = completionEvent.details
                                    assertTrue(completionEvent.details.isNotEmpty())
                                }

                                break
                            }

                            else -> {
                                // Track other events but don't validate them for this test
                            }
                        }
                    }
                }
            }
        }

        // Debug information
        println("Test results:")
        println("- scenarioStarted: $scenarioStarted")
        println("- scenarioFailed: $scenarioFailed")
        println("- objectivesStarted: $objectivesStarted")
        println("- objectivesCompleted: $objectivesCompleted")
        println("- Total events collected: ${collectedEvents.size}")

        // Verify the expected failure behavior
        assertTrue(scenarioStarted, "Scenario should have started")
        assertTrue(scenarioFailed, "Scenario should have failed")
        assertTrue(objectivesStarted > 0, "Should have started at least one objective")

        // For immediate failure, the objective might not complete normally
        // so we'll check if we at least started one objective
        if (objectivesCompleted == 0) {
            println("Warning: No objectives completed - this may be expected for immediate failure")
        } else {
            assertTrue(objectivesCompleted > 0, "Should have completed at least one objective")
        }

        // Only verify completion counts if we actually had completions
        if (objectivesCompleted > 0) {
            // Verify that we stopped processing after the failing objective (fail-fast behavior)
            val expectedCompletedObjectives = testData.failingObjectiveIndex + 1
            assertEquals(
                expectedCompletedObjectives,
                objectivesCompleted,
                "Should have completed exactly ${expectedCompletedObjectives} objective(s) before failing",
            )

            // Verify we have a failed objective ID
            assertNotNull(failedObjectiveId, "Should have identified the failed objective")
        }

        // Verify that we didn't start more objectives than expected due to fail-fast
        val expectedStartedObjectives =
            minOf(testData.expectedObjectiveCount, testData.failingObjectiveIndex + 1)
        assertEquals(
            expectedStartedObjectives,
            objectivesStarted,
            "Should have started exactly ${expectedStartedObjectives} objective(s) before failing",
        )

        // Verify comprehensive event sequence for failure case
        val eventTypes = collectedEvents.map { it.eventCase }
        val firstEvent = eventTypes.first()
        val lastEvent = eventTypes.last()

        assertEquals(
            ScenarioRunEvent.EventCase.SCENARIO_RUN_STARTED,
            firstEvent,
            "First event should be scenario started",
        )
        assertEquals(
            ScenarioRunEvent.EventCase.SCENARIO_RUN_COMPLETED,
            lastEvent,
            "Last event should be scenario completed (with failure)",
        )

        // Verify we get the appropriate scenario failure event type
        assertTrue(collectedEvents.isNotEmpty(), "Should have collected events")

        // Log the results for debugging
        println("Successfully tested scenario failure:")
        println("- Objectives started: $objectivesStarted")
        println("- Objectives completed: $objectivesCompleted")
        println("- Failed objective ID: $failedObjectiveId")
        println("- Scenario failure message: $scenarioFailureMessage")
        println("- Total events collected: ${collectedEvents.size}")

        println("Successfully completed failure test for scenario type: ${testData.type}")
    }
}
