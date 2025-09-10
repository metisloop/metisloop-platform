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

class RegressionScenarioStreamingIntegrationTest {

    @Test
    fun `should successfully stream regression scenario run events`() = testSafely { testHarness ->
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
                            Step("open_page", "Open the registration page"),
                            Step("fill_form", "Fill out registration form with valid data"),
                            Step("submit", "Submit the registration form"),
                            Step("verify_success", "Verify registration success message"),
                            Step("check_email", "Check confirmation email was sent"),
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
                    this.name = "Regression Tester"
                    this.role = "Automation Engineer"
                    this.traits.add(metisloop.gateways.metis.api.Trait.TRAIT_CURIOUS)
                }
            )

        personaResponse.status.requireSuccess("Create Persona failed")
        val personaId = personaResponse.persona.id

        // Create a regression scenario with multiple detailed objectives
        val createResponse =
            gatewayClient.createScenario(
                createScenarioRequest {
                    this.name = "User Registration Regression Test"
                    this.description = "Systematic validation of user registration flow"
                    this.personaId = personaId
                    this.initialUrl = "https://example.com/register"
                    this.scenarioType = ScenarioType.SCENARIO_TYPE_REGRESSION
                    this.objectives.add(
                        metisloop.gateways.metis.api.CreateScenarioRequest.Objective.newBuilder()
                            .setGoal("Validate registration form fields and validation")
                            .setExpectation(
                                "All required fields should be validated and show appropriate error messages"
                            )
                            .build()
                    )
                    this.objectives.add(
                        metisloop.gateways.metis.api.CreateScenarioRequest.Objective.newBuilder()
                            .setGoal("Complete successful registration workflow")
                            .setExpectation(
                                "User should be able to register and receive confirmation"
                            )
                            .build()
                    )
                    this.objectives.add(
                        metisloop.gateways.metis.api.CreateScenarioRequest.Objective.newBuilder()
                            .setGoal("Verify post-registration user experience")
                            .setExpectation(
                                "User should receive confirmation email and be able to log in"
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

        // Stream scenario run events with detailed tracking
        val collectedEvents = mutableListOf<metisloop.gateways.metis.api.ScenarioRunEvents>()
        var scenarioStarted = false
        var scenarioCompleted = false
        var objectivesStarted = 0
        var objectivesCompleted = 0
        var stepsGenerated = 0
        var stepsExecuted = 0
        var successfulSteps = 0
        var failedSteps = 0

        runBlocking {
            withTimeout(3.minutes) { // Longer timeout for regression tests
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
                                //                                assertEquals(
                                //
                                // "https://example.com/register",
                                //
                                // event.scenarioRunStarted.initialUrl,
                                //                                )
                                assertTrue(event.scenarioRunStarted.hasStartedAt())
                            }

                            metisloop.gateways.metis.api.ScenarioRunEvents.EventCase
                                .OBJECTIVE_STARTED -> {
                                objectivesStarted++
                                val objEvent = event.objectiveStarted
                                assertNotNull(objEvent.objectiveId)
                                assertTrue(objEvent.goal.isNotEmpty())
                                assertTrue(objEvent.hasStartedAt())
                                // Regression scenarios should have assertion/expectation
                                assertTrue(
                                    objEvent.hasAssertion() ||
                                        objEvent.goal.contains("validate") ||
                                        objEvent.goal.contains("verify")
                                )
                            }

                            metisloop.gateways.metis.api.ScenarioRunEvents.EventCase
                                .STEP_GENERATED -> {
                                stepsGenerated++
                                val stepEvent = event.stepGenerated
                                assertNotNull(stepEvent.objectiveId)
                                assertTrue(stepEvent.stepNumber > 0)
                                assertTrue(stepEvent.description.isNotEmpty())
                                assertTrue(stepEvent.hasGeneratedAt())
                                // Verify step descriptions are detailed for regression testing
                                assertTrue(
                                    stepEvent.description.length > 10,
                                    "Step descriptions should be detailed",
                                )
                            }

                            metisloop.gateways.metis.api.ScenarioRunEvents.EventCase
                                .STEP_EXECUTED -> {
                                stepsExecuted++
                                val stepEvent = event.stepExecuted
                                assertNotNull(stepEvent.objectiveId)
                                assertTrue(stepEvent.stepNumber > 0)
                                assertTrue(stepEvent.description.isNotEmpty())
                                assertTrue(stepEvent.hasExecutedAt())
                                assertTrue(stepEvent.hasAssets())

                                // Count success/failure for regression analysis
                                if (stepEvent.successful) {
                                    successfulSteps++
                                } else {
                                    failedSteps++
                                    // For regression tests, we want to see error details
                                    if (stepEvent.hasErrorMessage()) {
                                        assertTrue(stepEvent.errorMessage.isNotEmpty())
                                    }
                                }
                            }

                            metisloop.gateways.metis.api.ScenarioRunEvents.EventCase
                                .OBJECTIVE_COMPLETED -> {
                                objectivesCompleted++
                                val objEvent = event.objectiveCompleted
                                assertNotNull(objEvent.objectiveId)
                                assertTrue(objEvent.hasCompletedAt())

                                // Log objective completion for regression tracking
                                if (!objEvent.successful && objEvent.hasErrorMessage()) {
                                    assertTrue(objEvent.errorMessage.isNotEmpty())
                                }
                            }

                            metisloop.gateways.metis.api.ScenarioRunEvents.EventCase
                                .SCENARIO_RUN_COMPLETED -> {
                                scenarioCompleted = true
                                val completionEvent = event.scenarioRunCompleted
                                assertEquals(runId, completionEvent.runId)
                                assertTrue(completionEvent.hasCompletedAt())

                                // For regression tests, we want to know overall success/failure
                                if (
                                    !completionEvent.successful && completionEvent.hasErrorMessage()
                                ) {
                                    assertTrue(completionEvent.errorMessage.isNotEmpty())
                                }

                                // Exit the streaming loop when scenario is complete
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

        // Verify the expected event flow occurred for regression testing
        assertTrue(scenarioStarted, "Scenario should have started")
        assertTrue(scenarioCompleted, "Scenario should have completed")
        assertEquals(3, objectivesStarted, "Should have started 3 objectives")
        assertEquals(3, objectivesCompleted, "Should have completed 3 objectives")
        assertTrue(stepsGenerated > 0, "Should have generated some steps")
        assertTrue(stepsExecuted > 0, "Should have executed some steps")
        assertTrue(collectedEvents.isNotEmpty(), "Should have collected events")

        // Regression-specific validations
        assertTrue(
            stepsGenerated >= 3,
            "Regression tests should generate multiple steps per objective",
        )
        assertTrue(successfulSteps > 0, "Should have some successful steps")

        // Verify comprehensive event sequence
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

        // Verify systematic progression typical of regression testing
        val objectiveStartedCount =
            eventTypes.count {
                it == metisloop.gateways.metis.api.ScenarioRunEvents.EventCase.OBJECTIVE_STARTED
            }
        val objectiveCompletedCount =
            eventTypes.count {
                it == metisloop.gateways.metis.api.ScenarioRunEvents.EventCase.OBJECTIVE_COMPLETED
            }
        val stepGeneratedCount =
            eventTypes.count {
                it == metisloop.gateways.metis.api.ScenarioRunEvents.EventCase.STEP_GENERATED
            }
        val stepExecutedCount =
            eventTypes.count {
                it == metisloop.gateways.metis.api.ScenarioRunEvents.EventCase.STEP_EXECUTED
            }

        assertEquals(
            objectiveStartedCount,
            objectiveCompletedCount,
            "All started objectives should complete",
        )
        assertEquals(
            stepGeneratedCount,
            stepExecutedCount,
            "All generated steps should be executed",
        )
        assertTrue(
            stepGeneratedCount >= objectiveStartedCount,
            "Should have at least one step per objective",
        )
    }
}
