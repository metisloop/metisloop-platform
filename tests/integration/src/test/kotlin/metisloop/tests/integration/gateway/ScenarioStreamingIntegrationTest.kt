package metisloop.tests.integration.gateway

import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import metisloop.gateways.metis.api.ScenarioRunEvent
import metisloop.gateways.metis.api.ScenarioType
import metisloop.gateways.metis.api.createScenarioRequest
import metisloop.gateways.metis.api.getScenarioRequest
import metisloop.gateways.metis.api.listScenarioRunsRequest
import metisloop.gateways.metis.api.listScenariosRequest
import metisloop.gateways.metis.api.runScenarioRequest
import metisloop.gateways.metis.api.streamScenarioRunRequest
import metisloop.services.model.api.SubmitGenerationResponseKt.chatResponse
import metisloop.shared.api.ResponseStatus.StatusCode
import metisloop.shared.lib.ext.requireSuccess
import metisloop.shared.lib.ext.toJsonStruct
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.servers.Step
import metisloop.test.shared.servers.StepsResponse
import metisloop.test.shared.testSafely
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

class ScenarioStreamingIntegrationTest {

    data class ScenarioTestData(
        val type: ScenarioType,
        val name: String,
        val description: String,
        val personaName: String,
        val personaRole: String,
        val trait: metisloop.gateways.metis.api.Trait,
        val initialUrl: String,
        val objectives: List<Pair<String, String>>,
        val steps: List<Step>,
        val timeoutMinutes: Int,
        val expectedObjectiveCount: Int,
    )

    companion object {
        @JvmStatic
        fun scenarioTestData(): Stream<Arguments> =
            Stream.of(
                Arguments.of(
                    ScenarioTestData(
                        type = ScenarioType.SCENARIO_TYPE_EXPLORATORY,
                        name = "Exploratory Login Test",
                        description = "Explore login functionality with different approaches",
                        personaName = "Exploratory Tester",
                        personaRole = "QA Engineer",
                        trait = metisloop.gateways.metis.api.Trait.TRAIT_TECH_SAVVY,
                        initialUrl = "https://example.com/login",
                        objectives =
                            listOf(
                                "Explore login page interactions" to
                                    "User should be able to interact with all login elements",
                                "Test login with different credential combinations" to
                                    "System should handle various input scenarios appropriately",
                            ),
                        steps =
                            listOf(
                                Step("navigate", "Navigate to login page"),
                                Step("enter_credentials", "Enter username and password"),
                                Step("click_login", "Click login button"),
                                Step("verify_dashboard", "Verify dashboard is displayed"),
                            ),
                        timeoutMinutes = 2,
                        expectedObjectiveCount = 2,
                    )
                ),
                Arguments.of(
                    ScenarioTestData(
                        type = ScenarioType.SCENARIO_TYPE_REGRESSION,
                        name = "User Registration Regression Test",
                        description = "Systematic validation of user registration flow",
                        personaName = "Regression Tester",
                        personaRole = "Automation Engineer",
                        trait = metisloop.gateways.metis.api.Trait.TRAIT_CURIOUS,
                        initialUrl = "https://example.com/register",
                        objectives =
                            listOf(
                                "Validate registration form fields and validation" to
                                    "All required fields should be validated and show appropriate error messages",
                                "Complete successful registration workflow" to
                                    "User should be able to register and receive confirmation",
                                "Verify post-registration user experience" to
                                    "User should receive confirmation email and be able to log in",
                            ),
                        steps =
                            listOf(
                                Step("open_page", "Open the registration page"),
                                Step("fill_form", "Fill out registration form with valid data"),
                                Step("submit", "Submit the registration form"),
                                Step("verify_success", "Verify registration success message"),
                                Step("check_email", "Check confirmation email was sent"),
                            ),
                        timeoutMinutes = 3,
                        expectedObjectiveCount = 3,
                    )
                ),
            )
    }

    @ParameterizedTest
    @MethodSource("scenarioTestData")
    fun `should successfully stream scenario run events`(testData: ScenarioTestData) =
        testSafely { testHarness ->
            println("Testing scenario type: ${testData.type}")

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
                        val response = StepsResponse(testData.steps)
                        this.jsonResponse = response.toJsonStruct()
                    }
                }
            )

            testHarness.startMockBrowserUseService()

            testHarness.startMetisGateway()

            val gatewayClient =
                testHarness
                    .createMetisGatewayClient()
                    .withUserId("d318f93a-df5b-43e9-9b06-df7fb21a76b7")

            // Create a persona for the scenario
            val orgId = "orgId"
            val personaResponse =
                gatewayClient.createPersona(
                    metisloop.gateways.metis.api.createPersonaRequest {
                        this.orgId = orgId
                        this.name = testData.personaName
                        this.role = testData.personaRole
                        this.traits.add(testData.trait)
                    }
                )

            personaResponse.status.requireSuccess("Create Persona failed")
            val personaId = personaResponse.persona.id

            // Create scenario with type-specific configuration
            val createResponse =
                gatewayClient.createScenario(
                    createScenarioRequest {
                        this.orgId = orgId
                        this.name = testData.name
                        this.description = testData.description
                        this.personaId = personaId
                        this.initialUrl = testData.initialUrl
                        this.scenarioType = testData.type
                        testData.objectives.forEach { (goal, expectation) ->
                            this.objectives.add(
                                metisloop.gateways.metis.api.CreateScenarioRequest.Objective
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

            // Test GetScenario API - verify we can retrieve the created scenario
            val getScenarioResponse =
                gatewayClient.getScenario(getScenarioRequest { this.scenarioId = scenarioId })
            getScenarioResponse.status.requireSuccess("Get Scenario failed")
            assertTrue(
                getScenarioResponse.hasScenarios(),
                "Get Scenario should return scenario data",
            )

            val retrievedScenario = getScenarioResponse.scenarios
            assertEquals(scenarioId, retrievedScenario.id)
            assertEquals(testData.name, retrievedScenario.name)
            assertEquals(testData.description, retrievedScenario.description)
            assertEquals(personaId, retrievedScenario.personaId)
            assertEquals(testData.initialUrl, retrievedScenario.initialUrl)
            assertEquals(testData.type, retrievedScenario.scenarioType)
            assertEquals(testData.objectives.size, retrievedScenario.objectivesList.size)
            assertTrue(
                retrievedScenario.hasCreatedAt(),
                "Retrieved scenario should have created timestamp",
            )
            assertTrue(
                retrievedScenario.hasUpdatedAt(),
                "Retrieved scenario should have updated timestamp",
            )

            // Verify objectives match
            testData.objectives.forEachIndexed { index, (expectedGoal, expectedAssertion) ->
                val objective = retrievedScenario.objectivesList[index]
                assertEquals(expectedGoal, objective.goal)
                assertEquals(expectedAssertion, objective.assertion)
                assertTrue(objective.id.isNotEmpty(), "Objective should have non-empty ID")
            }

            // Test ListScenarios API - verify our scenario appears in the list
            val listScenariosResponse =
                gatewayClient.listScenarios(listScenariosRequest { this.orgId = orgId })
            listScenariosResponse.status.requireSuccess("List Scenarios failed")

            val createdScenario = listScenariosResponse.scenariosList.find { it.id == scenarioId }
            assertNotNull(createdScenario, "Created scenario should appear in list")
            assertEquals(testData.name, createdScenario.name)
            assertEquals(testData.type, createdScenario.scenarioType)
            assertEquals(testData.description, createdScenario.description)
            assertEquals(testData.objectives.size, createdScenario.objectivesList.size)

            // Run the scenario
            val runResponse =
                gatewayClient.runScenario(runScenarioRequest { this.scenarioId = scenarioId })
            runResponse.status.requireSuccess("Run Scenario failed")
            val runId = runResponse.id

            // Stream scenario run events with type-specific tracking
            val collectedEvents = mutableListOf<ScenarioRunEvent>()
            var scenarioStarted = false
            var scenarioCompleted = false
            var objectivesStarted = 0
            var objectivesCompleted = 0
            var stepsGenerated = 0
            var stepsStarted = 0
            var stepsExecuted = 0
            val stepIdToStepNumber = mutableMapOf<String, Int>()
            var successfulSteps = 0
            var failedSteps = 0
            var stepNumber = 0

            runBlocking {
                withTimeout(testData.timeoutMinutes.minutes) {
                    withContext(Dispatchers.IO) {
                        val eventIterator =
                            gatewayClient.streamScenarioRun(
                                streamScenarioRunRequest { this.runId = runId }
                            )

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
                                    stepNumber = 0 // reset steps
                                    objectivesStarted++
                                    val objEvent = event.objectiveStarted
                                    assertNotNull(objEvent.objectiveId)
                                    assertTrue(objEvent.goal.isNotEmpty())
                                    assertTrue(objEvent.assertion.isNotEmpty())
                                    assertTrue(objEvent.hasStartedAt())

                                    // No need to reset step mapping - step IDs are unique across
                                    // objectives

                                    // Regression scenarios should have validation patterns
                                    if (testData.type == ScenarioType.SCENARIO_TYPE_REGRESSION) {
                                        assertTrue(
                                            objEvent.hasAssertion() ||
                                                objEvent.goal.contains("validate") ||
                                                objEvent.goal.contains("verify")
                                        )
                                    }
                                }

                                ScenarioRunEvent.EventCase.STEP_GENERATED -> {
                                    stepsGenerated++
                                    val stepEvent = event.stepGenerated
                                    assertNotNull(
                                        stepEvent.stepId,
                                        "StepGenerated should have step_id",
                                    )
                                    assertTrue(
                                        stepEvent.stepId.isNotEmpty(),
                                        "StepGenerated step_id should not be empty",
                                    )
                                    assertNotNull(stepEvent.objectiveId)
                                    // Store step_id -> step_number mapping for later validation
                                    assertEquals(++stepNumber, stepEvent.stepNumber)
                                    stepIdToStepNumber[stepEvent.stepId] = stepEvent.stepNumber
                                    assertTrue(stepEvent.description.isNotEmpty())
                                    assertTrue(stepEvent.hasGeneratedAt())
                                }

                                ScenarioRunEvent.EventCase.STEP_STARTED -> {
                                    stepsStarted++
                                    val stepEvent = event.stepStarted
                                    assertNotNull(
                                        stepEvent.stepId,
                                        "StepStarted should have step_id",
                                    )
                                    assertTrue(
                                        stepEvent.stepId.isNotEmpty(),
                                        "StepStarted step_id should not be empty",
                                    )
                                    assertNotNull(stepEvent.objectiveId)
                                    // Validate step_number matches the one from STEP_GENERATED
                                    val expectedStepNumber = stepIdToStepNumber[stepEvent.stepId]
                                    assertNotNull(
                                        expectedStepNumber,
                                        "Step ID ${stepEvent.stepId} should have been seen in STEP_GENERATED",
                                    )
                                    assertEquals(
                                        expectedStepNumber,
                                        stepEvent.stepNumber,
                                        "Step number should match STEP_GENERATED for step ${stepEvent.stepId}",
                                    )
                                    assertTrue(stepEvent.hasStartedAt())
                                }

                                ScenarioRunEvent.EventCase.STEP_EXECUTED -> {
                                    stepsExecuted++
                                    val stepEvent = event.stepExecuted
                                    assertNotNull(
                                        stepEvent.stepId,
                                        "StepExecuted should have step_id",
                                    )
                                    assertTrue(
                                        stepEvent.stepId.isNotEmpty(),
                                        "StepExecuted step_id should not be empty",
                                    )
                                    assertNotNull(stepEvent.objectiveId)
                                    // Validate step_number matches the one from STEP_GENERATED
                                    val expectedStepNumber = stepIdToStepNumber[stepEvent.stepId]
                                    assertNotNull(
                                        expectedStepNumber,
                                        "Step ID ${stepEvent.stepId} should have been seen in STEP_GENERATED",
                                    )
                                    assertEquals(
                                        expectedStepNumber,
                                        stepEvent.stepNumber,
                                        "Step number should match STEP_GENERATED for step ${stepEvent.stepId}",
                                    )
                                    assertTrue(stepEvent.description.isNotEmpty())
                                    assertTrue(stepEvent.hasExecutedAt())
                                    assertTrue(stepEvent.hasAssets())

                                    if (stepEvent.successful) {
                                        successfulSteps++
                                    } else {
                                        failedSteps++
                                        if (stepEvent.hasErrorMessage()) {
                                            assertTrue(stepEvent.errorMessage.isNotEmpty())
                                        }
                                    }
                                }

                                ScenarioRunEvent.EventCase.OBJECTIVE_COMPLETED -> {
                                    objectivesCompleted++
                                    val objEvent = event.objectiveCompleted
                                    assertNotNull(objEvent.objectiveId)
                                    assertTrue(objEvent.hasCompletedAt())

                                    if (!objEvent.successful && objEvent.hasErrorMessage()) {
                                        assertTrue(objEvent.errorMessage.isNotEmpty())
                                    }
                                }

                                ScenarioRunEvent.EventCase.SCENARIO_RUN_COMPLETED -> {
                                    scenarioCompleted = true
                                    val completionEvent = event.scenarioRunCompleted
                                    assertEquals(runId, completionEvent.runId)
                                    assertTrue(completionEvent.hasCompletedAt())

                                    if (
                                        !completionEvent.successful &&
                                            completionEvent.hasErrorMessage()
                                    ) {
                                        assertTrue(completionEvent.errorMessage.isNotEmpty())
                                    }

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

            // Test ListScenarioRuns API - verify our run appears in the filtered list
            val listRunsResponse =
                gatewayClient.listScenarioRuns(
                    listScenarioRunsRequest {
                        this.filter =
                            metisloop.gateways.metis.api.ListScenarioRunsRequestKt.filter {
                                this.scenarioId = scenarioId
                            }
                    }
                )
            listRunsResponse.status.requireSuccess("List Scenario Runs failed")

            val scenarioRun = listRunsResponse.scenarioRunsList.find { it.id == runId }
            assertNotNull(scenarioRun, "Completed run should appear in filtered list")
            assertEquals(scenarioId, scenarioRun.scenarioId)
            assertTrue(scenarioRun.hasStartedAt())
            // assertTrue(scenarioRun.hasCompletedAt())

            // Verify the expected event flow occurred
            assertTrue(scenarioStarted, "${testData.type} scenario should have started")
            assertTrue(scenarioCompleted, "${testData.type} scenario should have completed")
            assertEquals(
                testData.expectedObjectiveCount,
                objectivesStarted,
                "Should have started ${testData.expectedObjectiveCount} objectives",
            )
            assertEquals(
                testData.expectedObjectiveCount,
                objectivesCompleted,
                "Should have completed ${testData.expectedObjectiveCount} objectives",
            )
            assertTrue(stepsGenerated > 0, "Should have generated some steps")
            assertTrue(stepsStarted > 0, "Should have started some steps")
            assertTrue(stepsExecuted > 0, "Should have executed some steps")
            assertTrue(collectedEvents.isNotEmpty(), "Should have collected events")

            // Type-specific validations
            if (testData.type == ScenarioType.SCENARIO_TYPE_REGRESSION) {
                assertTrue(
                    stepsGenerated >= 3,
                    "Regression tests should generate multiple steps per objective",
                )
            }
            assertTrue(successfulSteps > 0, "Should have some successful steps")

            // Verify comprehensive event sequence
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
                "Last event should be scenario completed",
            )

            // Verify systematic progression
            val objectiveStartedCount =
                eventTypes.count { it == ScenarioRunEvent.EventCase.OBJECTIVE_STARTED }
            val objectiveCompletedCount =
                eventTypes.count { it == ScenarioRunEvent.EventCase.OBJECTIVE_COMPLETED }
            val stepGeneratedCount =
                eventTypes.count { it == ScenarioRunEvent.EventCase.STEP_GENERATED }
            val stepStartedCount =
                eventTypes.count { it == ScenarioRunEvent.EventCase.STEP_STARTED }
            val stepExecutedCount =
                eventTypes.count { it == ScenarioRunEvent.EventCase.STEP_EXECUTED }

            assertEquals(
                objectiveStartedCount,
                objectiveCompletedCount,
                "All started objectives should complete",
            )
            assertEquals(
                stepGeneratedCount,
                stepStartedCount,
                "All generated steps should be started",
            )
            assertEquals(
                stepStartedCount,
                stepExecutedCount,
                "All started steps should be executed",
            )
            assertTrue(
                stepGeneratedCount >= objectiveStartedCount,
                "Should have at least one step per objective",
            )

            // Test GetScenario error cases
            // Test 1: Non-existent scenario ID should return NOT_FOUND
            val notFoundResponse =
                gatewayClient.getScenario(
                    getScenarioRequest { this.scenarioId = "non-existent-id" }
                )
            assertEquals(
                StatusCode.STATUS_CODE_NOT_FOUND,
                notFoundResponse.status.code,
                "Should return NOT_FOUND for non-existent scenario",
            )

            // Test 2: Blank scenario ID should return VALIDATION_ERROR
            val blankIdResponse =
                gatewayClient.getScenario(getScenarioRequest { this.scenarioId = "" })
            assertEquals(
                StatusCode.STATUS_CODE_VALIDATION_ERROR,
                blankIdResponse.status.code,
                "Should return VALIDATION_ERROR for blank scenario ID",
            )

            println("Successfully completed test for scenario type: ${testData.type}")
        }
}
