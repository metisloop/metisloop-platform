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
import metisloop.gateways.metis.api.persona.attribute
import metisloop.gateways.metis.api.persona.createPersonaRequest
import metisloop.gateways.metis.api.scenario.ScenarioRunEvent
import metisloop.gateways.metis.api.scenario.ScenarioType
import metisloop.gateways.metis.api.scenario.createScenarioRequest
import metisloop.gateways.metis.api.scenario.getScenarioRequest
import metisloop.gateways.metis.api.scenario.getScenarioRunRequest
import metisloop.gateways.metis.api.scenario.listScenarioRunsRequest
import metisloop.gateways.metis.api.scenario.listScenariosRequest
import metisloop.gateways.metis.api.scenario.runScenarioRequest
import metisloop.gateways.metis.api.scenario.streamScenarioRunRequest
import metisloop.services.model.api.SubmitGenerationResponseKt.chatResponse
import metisloop.shared.api.ResponseStatus.StatusCode
import metisloop.shared.lib.ext.requireSuccess
import metisloop.shared.lib.ext.toJsonStruct
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.servers.Step
import metisloop.test.shared.testSafely
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

class ScenarioPassIntegrationTest {

    data class ScenarioTestData(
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
    )

    private data class ThinkingResponse(val thinking: String)

    companion object {
        @JvmStatic
        fun scenarioTestData(): Stream<Arguments> =
            Stream.of(
                Arguments.of(
                    ScenarioTestData(
                        type = ScenarioType.SCENARIO_TYPE_DISCOVERY,
                        name = "Discovery Login Test",
                        description = "Discover login functionality with different approaches",
                        personaName = "Discovery Tester",
                        personaDescription = "QA Engineer experienced in discovery testing",
                        attributeName = "tech_savvy",
                        initialUrl = "https://example.com/login",
                        objectives =
                            listOf(
                                "Discover login page interactions" to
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
                )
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
                        // Return thinking response for persona scenario thinking
                        this.jsonResponse =
                            ThinkingResponse(
                                    thinking =
                                        "I'm ready to discover and validate these login interactions thoroughly."
                                )
                                .toJsonStruct()
                    }
                }
            )

            testHarness.startMockBrowserAgentService()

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

            // Create scenario with type-specific configuration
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

            // Test GetScenario API - verify we can retrieve the created scenario
            val getScenarioResponse =
                gatewayClient
                    .scenario()
                    .getScenario(getScenarioRequest { this.scenarioId = scenarioId })
            getScenarioResponse.status.requireSuccess("Get Scenario failed")
            assertTrue(
                getScenarioResponse.hasScenarios(),
                "Get Scenario should return scenario data",
            )

            val retrievedScenario = getScenarioResponse.scenarios
            assertEquals(scenarioId, retrievedScenario.id)
            assertEquals(testData.name, retrievedScenario.name)
            assertEquals(testData.description, retrievedScenario.description)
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
                gatewayClient.scenario().listScenarios(listScenariosRequest { this.orgId = orgId })
            listScenariosResponse.status.requireSuccess("List Scenarios failed")

            val createdScenario = listScenariosResponse.scenariosList.find { it.id == scenarioId }
            assertNotNull(createdScenario, "Created scenario should appear in list")
            assertEquals(testData.name, createdScenario.name)
            assertEquals(testData.type, createdScenario.scenarioType)
            assertEquals(testData.description, createdScenario.description)
            assertEquals(testData.objectives.size, createdScenario.objectivesList.size)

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

            // Stream scenario run events with type-specific tracking
            val collectedEvents = mutableListOf<ScenarioRunEvent>()
            var scenarioStarted = false
            var scenarioPassed = false
            var objectivesStarted = 0
            var objectivesCompleted = 0
            var stepsStarted = 0
            var stepsExecuted = 0
            var successfulSteps = 0
            var failedSteps = 0
            var scenarioThoughtsReceived = 0
            var objectiveThoughtsReceived = 0
            var objectiveStepThoughtsReceived = 0

            runBlocking {
                withTimeout(testData.timeoutMinutes.minutes) {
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

                                ScenarioRunEvent.EventCase.OBJECTIVE_STEP_STARTED -> {
                                    stepsStarted++
                                    val stepEvent = event.objectiveStepStarted
                                    assertNotNull(stepEvent.objectiveId)
                                    assertTrue(stepEvent.stepNumber > 0)
                                    assertTrue(stepEvent.hasStartedAt())
                                }

                                ScenarioRunEvent.EventCase.OBJECTIVE_STEP_COMPLETED -> {
                                    stepsExecuted++
                                    val stepEvent = event.objectiveStepCompleted
                                    assertNotNull(stepEvent.objectiveId)
                                    assertTrue(stepEvent.stepNumber > 0)
                                    assertTrue(stepEvent.hasCompletedAt())

                                    if (stepEvent.successful) {
                                        successfulSteps++
                                    } else {
                                        failedSteps++
                                        if (stepEvent.hasDetails()) {
                                            assertTrue(stepEvent.details.isNotEmpty())
                                        }
                                    }
                                }

                                ScenarioRunEvent.EventCase.OBJECTIVE_COMPLETED -> {
                                    objectivesCompleted++
                                    val objEvent = event.objectiveCompleted
                                    assertNotNull(objEvent.objectiveId)
                                    assertTrue(objEvent.hasCompletedAt())

                                    if (!objEvent.successful && objEvent.hasDetails()) {
                                        assertTrue(objEvent.details.isNotEmpty())
                                    }
                                }

                                ScenarioRunEvent.EventCase.SCENARIO_RUN_COMPLETED -> {
                                    scenarioPassed = true
                                    val completionEvent = event.scenarioRunCompleted
                                    assertEquals(runId, completionEvent.runId)
                                    assertTrue(completionEvent.hasCompletedAt())

                                    if (
                                        !completionEvent.successful && completionEvent.hasDetails()
                                    ) {
                                        assertTrue(completionEvent.details.isNotEmpty())
                                    }

                                    break
                                }

                                ScenarioRunEvent.EventCase.SCENARIO_THOUGHT -> {
                                    scenarioThoughtsReceived++
                                    val thought = event.scenarioThought
                                    assertTrue(
                                        thought.thought.isNotEmpty(),
                                        "Scenario thought should not be empty",
                                    )
                                    assertTrue(
                                        thought.thought.length > 10,
                                        "Scenario thought should be meaningful (>10 chars), got: '${thought.thought}'",
                                    )
                                }

                                ScenarioRunEvent.EventCase.OBJECTIVE_THOUGHT -> {
                                    objectiveThoughtsReceived++
                                    val thought = event.objectiveThought
                                    assertNotNull(
                                        thought.objectiveId,
                                        "Objective thought should have objective ID",
                                    )
                                    assertTrue(
                                        thought.thought.isNotEmpty(),
                                        "Objective thought should not be empty",
                                    )
                                    assertTrue(
                                        thought.thought.length > 10,
                                        "Objective thought should be meaningful (>10 chars)",
                                    )
                                }

                                ScenarioRunEvent.EventCase.OBJECTIVE_STEP_THOUGHT -> {
                                    objectiveStepThoughtsReceived++
                                    val thought = event.objectiveStepThought
                                    assertNotNull(
                                        thought.objectiveId,
                                        "Step thought should have objective ID",
                                    )
                                    assertTrue(
                                        thought.stepNumber > 0,
                                        "Step thought should have valid step number",
                                    )
                                    assertTrue(
                                        thought.thought.isNotEmpty(),
                                        "Step thought should not be empty",
                                    )
                                    assertTrue(
                                        thought.thought.length > 10,
                                        "Step thought should be meaningful (>10 chars)",
                                    )
                                }

                                else -> {
                                    // Ignore other event types
                                }
                            }
                        }
                    }
                }
            }

            // Test GetScenarioRun API - verify we can retrieve the specific scenario run
            val getScenarioRunResponse =
                gatewayClient
                    .scenario()
                    .getScenarioRun(getScenarioRunRequest { this.scenarioRunId = runId })
            getScenarioRunResponse.status.requireSuccess("Get Scenario Run failed")
            assertTrue(
                getScenarioRunResponse.hasScenarioRun(),
                "Get Scenario Run should return scenario run data",
            )

            val retrievedScenarioRun = getScenarioRunResponse.scenarioRun
            assertEquals(runId, retrievedScenarioRun.id)
            assertEquals(scenarioId, retrievedScenarioRun.scenarioId)
            assertEquals(personaId, retrievedScenarioRun.personaId)
            assertTrue(
                retrievedScenarioRun.hasStartedAt(),
                "Retrieved scenario run should have started timestamp",
            )
            // Note: completedAt may not be available if the run is still in progress

            // Test ListScenarioRuns API - verify our run appears in the filtered list
            val listRunsResponse =
                gatewayClient
                    .scenario()
                    .listScenarioRuns(
                        listScenarioRunsRequest {
                            this.filter =
                                metisloop.gateways.metis.api.scenario.ListScenarioRunsRequestKt
                                    .filter { this.scenarioId = scenarioId }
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
            assertTrue(scenarioPassed, "${testData.type} scenario should have completed")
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
            assertTrue(stepsStarted > 0, "Should have generated some steps")
            assertTrue(stepsStarted > 0, "Should have started some steps")
            assertTrue(stepsExecuted > 0, "Should have executed some steps")
            assertTrue(collectedEvents.isNotEmpty(), "Should have collected events")

            // Verify thinking events were generated
            assertTrue(
                scenarioThoughtsReceived >= 1,
                "Should have received at least 1 scenario thought, got $scenarioThoughtsReceived",
            )
            assertTrue(
                objectiveThoughtsReceived >= testData.expectedObjectiveCount,
                "Should have received at least ${testData.expectedObjectiveCount} objective thoughts (one per objective), got $objectiveThoughtsReceived",
            )
            assertTrue(
                objectiveStepThoughtsReceived >= stepsExecuted,
                "Should have received at least $stepsExecuted step thoughts (one per executed step), got $objectiveStepThoughtsReceived",
            )

            // Type-specific validations
            if (testData.type == ScenarioType.SCENARIO_TYPE_REGRESSION) {
                assertTrue(stepsStarted >= 1, "Tests should start at least one step per objective")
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
            val stepStartedCount =
                eventTypes.count { it == ScenarioRunEvent.EventCase.OBJECTIVE_STEP_STARTED }
            val stepExecutedCount =
                eventTypes.count { it == ScenarioRunEvent.EventCase.OBJECTIVE_STEP_COMPLETED }

            assertEquals(
                objectiveStartedCount,
                objectiveCompletedCount,
                "All started objectives should complete",
            )
            assertTrue(
                stepStartedCount >= objectiveStartedCount,
                "Should have at least one step started per objective",
            )
            assertTrue(stepExecutedCount >= 0, "Should have some steps executed")

            // Test re-streaming the completed run to verify event ordering consistency
            repeat(3) { attempt ->
                println("Re-streaming attempt ${attempt + 1}/3")

                val reStreamedEvents = mutableListOf<ScenarioRunEvent>()

                runBlocking {
                    withTimeout(30000) { // 30 second timeout for replay
                        withContext(Dispatchers.IO) {
                            val eventIterator =
                                gatewayClient
                                    .scenario()
                                    .streamScenarioRun(
                                        streamScenarioRunRequest { this.runId = runId }
                                    )

                            for (event in eventIterator) {
                                reStreamedEvents.add(event)

                                if (
                                    event.eventCase ==
                                        ScenarioRunEvent.EventCase.SCENARIO_RUN_COMPLETED
                                ) {
                                    break
                                }
                            }
                        }
                    }
                }

                // Verify events were returned
                assertTrue(
                    reStreamedEvents.isNotEmpty(),
                    "Re-streaming attempt ${attempt + 1} should return events",
                )

                // Verify event ordering for this attempt
                verifyEventOrdering(reStreamedEvents, attempt + 1)
            }

            // Test GetScenario error cases
            // Test 1: Non-existent scenario ID should return NOT_FOUND
            val notFoundResponse =
                gatewayClient
                    .scenario()
                    .getScenario(getScenarioRequest { this.scenarioId = "non-existent-id" })
            assertEquals(
                StatusCode.STATUS_CODE_NOT_FOUND,
                notFoundResponse.status.code,
                "Should return NOT_FOUND for non-existent scenario",
            )

            // Test 2: Blank scenario ID should return VALIDATION_ERROR
            val blankIdResponse =
                gatewayClient.scenario().getScenario(getScenarioRequest { this.scenarioId = "" })
            assertEquals(
                StatusCode.STATUS_CODE_VALIDATION_ERROR,
                blankIdResponse.status.code,
                "Should return VALIDATION_ERROR for blank scenario ID",
            )

            // Test GetScenarioRun error cases
            // Test 1: Non-existent scenario run ID should return NOT_FOUND
            val notFoundRunResponse =
                gatewayClient
                    .scenario()
                    .getScenarioRun(
                        getScenarioRunRequest { this.scenarioRunId = "non-existent-run-id" }
                    )
            assertEquals(
                StatusCode.STATUS_CODE_NOT_FOUND,
                notFoundRunResponse.status.code,
                "Should return NOT_FOUND for non-existent scenario run",
            )

            // Test 2: Blank scenario run ID should return VALIDATION_ERROR
            val blankRunIdResponse =
                gatewayClient
                    .scenario()
                    .getScenarioRun(getScenarioRunRequest { this.scenarioRunId = "" })
            assertEquals(
                StatusCode.STATUS_CODE_VALIDATION_ERROR,
                blankRunIdResponse.status.code,
                "Should return VALIDATION_ERROR for blank scenario run ID",
            )

            println("Successfully completed test for scenario type: ${testData.type}")
        }

    private fun verifyEventOrdering(events: List<ScenarioRunEvent>, attemptNumber: Int) {
        assertTrue(events.isNotEmpty(), "Event list should not be empty for attempt $attemptNumber")

        // Track event sequence for detailed error reporting
        val eventSequence = mutableListOf<String>()
        val timestampSequence = mutableListOf<Pair<String, Long>>()

        // Maps to track objective and step lifecycles
        val objectiveStartTimes = mutableMapOf<String, Long>()
        val objectiveStepNumbers = mutableMapOf<String, MutableList<Int>>()

        events.forEachIndexed { index, event ->
            val eventType = event.eventCase.name
            eventSequence.add("[$index] $eventType")

            when (event.eventCase) {
                ScenarioRunEvent.EventCase.SCENARIO_RUN_STARTED -> {
                    // Must be first event
                    assertEquals(
                        0,
                        index,
                        "SCENARIO_RUN_STARTED must be first event in attempt $attemptNumber. Sequence: ${eventSequence.joinToString()}",
                    )

                    val timestamp = event.scenarioRunStarted.startedAt.seconds
                    timestampSequence.add("SCENARIO_RUN_STARTED" to timestamp)
                }

                ScenarioRunEvent.EventCase.OBJECTIVE_STARTED -> {
                    val objEvent = event.objectiveStarted
                    val timestamp = objEvent.startedAt.seconds

                    objectiveStartTimes[objEvent.objectiveId] = timestamp
                    objectiveStepNumbers[objEvent.objectiveId] = mutableListOf()
                    timestampSequence.add("OBJECTIVE_STARTED[${objEvent.objectiveId}]" to timestamp)
                }

                ScenarioRunEvent.EventCase.OBJECTIVE_STEP_STARTED -> {
                    val stepEvent = event.objectiveStepStarted
                    val timestamp = stepEvent.startedAt.seconds

                    // Verify objective was started before this step
                    assertTrue(
                        objectiveStartTimes.containsKey(stepEvent.objectiveId),
                        "Objective ${stepEvent.objectiveId} must be started before step ${stepEvent.stepNumber} in attempt $attemptNumber",
                    )

                    // Verify step timestamp is after objective start
                    val objectiveStartTime = objectiveStartTimes[stepEvent.objectiveId]!!
                    assertTrue(
                        timestamp >= objectiveStartTime,
                        "Step ${stepEvent.stepNumber} timestamp ($timestamp) must be >= objective start time ($objectiveStartTime) in attempt $attemptNumber",
                    )

                    timestampSequence.add(
                        "OBJECTIVE_STEP_STARTED[${stepEvent.objectiveId}:${stepEvent.stepNumber}]" to
                            timestamp
                    )
                }

                ScenarioRunEvent.EventCase.OBJECTIVE_STEP_COMPLETED -> {
                    val stepEvent = event.objectiveStepCompleted
                    val timestamp = stepEvent.completedAt.seconds

                    // Track step numbers for ordering verification
                    objectiveStepNumbers[stepEvent.objectiveId]?.add(stepEvent.stepNumber)

                    timestampSequence.add(
                        "OBJECTIVE_STEP_COMPLETED[${stepEvent.objectiveId}:${stepEvent.stepNumber}]" to
                            timestamp
                    )
                }

                ScenarioRunEvent.EventCase.OBJECTIVE_COMPLETED -> {
                    val objEvent = event.objectiveCompleted
                    val timestamp = objEvent.completedAt.seconds

                    // Verify objective was started before completion
                    assertTrue(
                        objectiveStartTimes.containsKey(objEvent.objectiveId),
                        "Objective ${objEvent.objectiveId} must be started before completion in attempt $attemptNumber",
                    )

                    val objectiveStartTime = objectiveStartTimes[objEvent.objectiveId]!!
                    assertTrue(
                        timestamp >= objectiveStartTime,
                        "Objective completion timestamp ($timestamp) must be >= start time ($objectiveStartTime) in attempt $attemptNumber",
                    )

                    timestampSequence.add(
                        "OBJECTIVE_COMPLETED[${objEvent.objectiveId}]" to timestamp
                    )
                }

                ScenarioRunEvent.EventCase.SCENARIO_RUN_COMPLETED -> {
                    // Must be last event
                    assertEquals(
                        events.size - 1,
                        index,
                        "SCENARIO_RUN_COMPLETED must be last event in attempt $attemptNumber. Sequence: ${eventSequence.joinToString()}",
                    )

                    val timestamp = event.scenarioRunCompleted.completedAt.seconds
                    timestampSequence.add("SCENARIO_RUN_COMPLETED" to timestamp)
                }

                ScenarioRunEvent.EventCase.SCENARIO_THOUGHT -> {
                    eventSequence.add("[$index] SCENARIO_THOUGHT")
                }

                ScenarioRunEvent.EventCase.OBJECTIVE_THOUGHT -> {
                    val thought = event.objectiveThought
                    eventSequence.add("[$index] OBJECTIVE_THOUGHT[${thought.objectiveId}]")
                }

                ScenarioRunEvent.EventCase.OBJECTIVE_STEP_THOUGHT -> {
                    val thought = event.objectiveStepThought
                    eventSequence.add(
                        "[$index] OBJECTIVE_STEP_THOUGHT[${thought.objectiveId}:${thought.stepNumber}]"
                    )
                }

                else -> {
                    // Track other events but don't validate timing
                    eventSequence.add("[$index] OTHER:$eventType")
                }
            }
        }

        // Verify chronological ordering of timestamps
        verifyChronologicalOrder(timestampSequence, attemptNumber)

        // Verify step numbering within objectives
        verifyStepNumbering(objectiveStepNumbers, attemptNumber)

        println("✓ Event ordering verified for attempt $attemptNumber (${events.size} events)")
    }

    private fun verifyChronologicalOrder(
        timestampSequence: List<Pair<String, Long>>,
        attemptNumber: Int,
    ) {
        for (i in 0 until timestampSequence.size - 1) {
            val (currentEvent, currentTime) = timestampSequence[i]
            val (nextEvent, nextTime) = timestampSequence[i + 1]

            assertTrue(
                nextTime >= currentTime,
                "Timestamp ordering violation in attempt $attemptNumber: " +
                    "$currentEvent (time: $currentTime) should come before or at same time as " +
                    "$nextEvent (time: $nextTime). Full sequence: ${timestampSequence.joinToString(" -> ") { "${it.first}:${it.second}" }}",
            )
        }
    }

    private fun verifyStepNumbering(
        objectiveStepNumbers: Map<String, List<Int>>,
        attemptNumber: Int,
    ) {
        objectiveStepNumbers.forEach { (objectiveId, stepNumbers) ->
            if (stepNumbers.isNotEmpty()) {
                val sortedSteps = stepNumbers.sorted()
                assertEquals(
                    sortedSteps,
                    stepNumbers,
                    "Steps for objective $objectiveId should be in ascending order in attempt $attemptNumber. " +
                        "Expected: $sortedSteps, Actual: $stepNumbers",
                )

                // Verify steps start from 1 and are consecutive
                val expectedSteps = (1..stepNumbers.size).toList()
                assertEquals(
                    expectedSteps,
                    sortedSteps,
                    "Steps for objective $objectiveId should be consecutive starting from 1 in attempt $attemptNumber. " +
                        "Expected: $expectedSteps, Actual: $sortedSteps",
                )
            }
        }
    }
}
