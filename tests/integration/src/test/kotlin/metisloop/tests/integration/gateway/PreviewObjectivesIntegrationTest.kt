package metisloop.tests.integration.gateway

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import metisloop.gateways.metis.api.scenario.previewObjectivesRequest
import metisloop.services.model.api.SubmitGenerationResponseKt.chatResponse
import metisloop.shared.lib.ext.requireSuccess
import metisloop.shared.lib.ext.toJsonStruct
import metisloop.test.shared.SCENARIO_SERVICE_PORT
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely
import org.junit.jupiter.api.Test

class PreviewObjectivesIntegrationTest {

    data class ObjectivesList(val objectives: List<ObjectiveData>)

    data class ObjectiveData(val goal: String, val assertion: String)

    @Test
    fun `should successfully preview objectives for a scenario`() = testSafely { testHarness ->
        // Setup: Start required services
        val dbCredentials = testHarness.startDatabase()

        testHarness.startScenarioService(SCENARIO_SERVICE_PORT, createDbConfigStore(dbCredentials))

        // Setup mock model service to return sample objectives
        val mockObjectives =
            ObjectivesList(
                objectives =
                    listOf(
                        ObjectiveData(
                            goal = "User navigates to the login page",
                            assertion =
                                "Login form should be visible with username and password fields",
                        ),
                        ObjectiveData(
                            goal = "User enters valid credentials",
                            assertion =
                                "Login button should be enabled after entering valid credentials",
                        ),
                        ObjectiveData(
                            goal = "User submits login form",
                            assertion =
                                "User should be redirected to dashboard upon successful login",
                        ),
                    )
            )

        testHarness.startMockModelService(
            chatGenerator = { chatResponse { this.jsonResponse = mockObjectives.toJsonStruct() } }
        )

        testHarness.startMetisGateway()

        val gatewayClient =
            testHarness
                .createMetisGatewayClient()
                .withUserId("d318f93a-df5b-43e9-9b06-df7fb21a76b7")

        // Test: Preview objectives for a login scenario
        val previewResponse =
            gatewayClient
                .scenario()
                .previewObjectives(
                    previewObjectivesRequest {
                        this.scenarioName = "User Login Flow Test"
                        this.scenarioDescription =
                            "Test the complete user login process including form validation and successful authentication"
                    }
                )

        // Verify response
        previewResponse.status.requireSuccess("Preview Objectives failed")
        assertEquals(3, previewResponse.objectivesList.size)

        // Verify first objective
        val firstObjective = previewResponse.objectivesList[0]
        assertEquals("User navigates to the login page", firstObjective.goal)
        assertEquals(
            "Login form should be visible with username and password fields",
            firstObjective.assertion,
        )

        // Verify second objective
        val secondObjective = previewResponse.objectivesList[1]
        assertEquals("User enters valid credentials", secondObjective.goal)
        assertEquals(
            "Login button should be enabled after entering valid credentials",
            secondObjective.assertion,
        )

        // Verify third objective
        val thirdObjective = previewResponse.objectivesList[2]
        assertEquals("User submits login form", thirdObjective.goal)
        assertEquals(
            "User should be redirected to dashboard upon successful login",
            thirdObjective.assertion,
        )

        // Verify all objectives have non-empty goals and assertions
        previewResponse.objectivesList.forEach { objective ->
            assertTrue(objective.goal.isNotEmpty(), "Objective goal should not be empty")
            assertTrue(objective.assertion.isNotEmpty(), "Objective assertion should not be empty")
        }
    }
}
