package metisloop.tests.integration.gateway

import metisloop.gateways.metis.api.ScenarioType
import metisloop.gateways.metis.api.createScenarioRequest
import metisloop.gateways.metis.api.listScenariosRequest
import metisloop.services.model.api.SubmitGenerationResponseKt.chatResponse
import metisloop.shared.lib.ext.toJsonStruct
import metisloop.shared.proto.ext.requireSuccess
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely
import metisloop.workflow.flows.prompt.template.Step
import metisloop.workflow.flows.prompt.template.StepsResponse
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ScenarioGatewayIntegrationTest {

    @Test
    fun `should successfully create and list scenarios through gateway`() =
        testSafely { testHarness ->
            // Setup: Start database and services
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

            testHarness.startMockModelService(
                chatGenerator = {
                    chatResponse {
                        val steps = listOf(Step("step1", "blah1"), Step("step2", "blah2"))
                        val response = StepsResponse(steps)
                        this.jsonResponse = response.toJsonStruct()
                    }
                }
            )

            testHarness.startMetisGateway()

            val gatewayClient = testHarness.createMetisGatewayClient()

            // First create a persona to use in scenarios
            val personaResponse =
                gatewayClient.createPersona(
                    metisloop.gateways.metis.api.createPersonaRequest {
                        this.name = "Test User"
                        this.role = "Software Tester"
                        this.traits.add(metisloop.gateways.metis.api.Trait.TRAIT_TECH_SAVVY)
                    }
                )

            personaResponse.status.requireSuccess("Create Persona failed")
            val personaId = personaResponse.persona.id

            // Test 1: Create a scenario
            val createResponse =
                gatewayClient.createScenario(
                    createScenarioRequest {
                        this.name = "Test Login Flow"
                        this.description = "Test user login functionality"
                        this.personaId = personaId
                        this.initialUrl = "https://example.com/login"
                        this.scenarioType = ScenarioType.SCENARIO_TYPE_EXPLORATORY
                        this.objectives.add(
                            metisloop.gateways.metis.api.CreateScenarioRequest.Objective
                                .newBuilder()
                                .setGoal("Navigate to login page")
                                .setExpectation("Login form should be visible")
                                .build()
                        )
                        this.objectives.add(
                            metisloop.gateways.metis.api.CreateScenarioRequest.Objective
                                .newBuilder()
                                .setGoal("Enter valid credentials and login")
                                .setExpectation("User should be redirected to dashboard")
                                .build()
                        )
                    }
                )

            createResponse.status.requireSuccess("Create Scenario failed")
            assertTrue(createResponse.id.isNotEmpty())

            val scenarioId = createResponse.id

            // Test 2: Create a second scenario for list testing
            val createResponse2 =
                gatewayClient.createScenario(
                    createScenarioRequest {
                        this.name = "Test Registration Flow"
                        this.description = "Test new user registration"
                        this.personaId = personaId
                        this.scenarioType = ScenarioType.SCENARIO_TYPE_REGRESSION
                        this.initialUrl = "https://example.com/register"
                        this.objectives.add(
                            metisloop.gateways.metis.api.CreateScenarioRequest.Objective
                                .newBuilder()
                                .setGoal("Fill registration form")
                                .setExpectation("Form should accept valid input")
                                .build()
                        )
                    }
                )

            createResponse2.status.requireSuccess("Create second Scenario failed")
            val scenarioId2 = createResponse2.id

            // Test 3: List all scenarios
            val listResponse = gatewayClient.listScenarios(listScenariosRequest {})

            listResponse.status.requireSuccess("List Scenarios failed")
            assertEquals(2, listResponse.scenariosList.size as Any)

            val listedScenarios = listResponse.scenariosList.sortedBy { it.name }

            // Verify first scenario in list
            val firstScenario = listedScenarios.find { it.id == scenarioId }
            assertNotNull(firstScenario as Any)
            assertEquals("Test Login Flow", firstScenario.name)
            assertEquals("Test user login functionality", firstScenario.description)
            assertEquals(personaId, firstScenario.personaId)
            assertEquals("https://example.com/login", firstScenario.initialUrl)
            assertEquals(2, firstScenario.objectivesList.size as Any)
            assertTrue(firstScenario.hasCreatedAt())
            assertTrue(firstScenario.hasUpdatedAt())

            // Verify objectives
            val objective1 = firstScenario.objectivesList[0]
            assertEquals("Navigate to login page", objective1.goal)
            assertEquals("Login form should be visible", objective1.expectation)

            val objective2 = firstScenario.objectivesList[1]
            assertEquals("Enter valid credentials and login", objective2.goal)
            assertEquals("User should be redirected to dashboard", objective2.expectation)

            // Verify second scenario in list
            val secondScenario = listedScenarios.find { it.id == scenarioId2 }
            assertNotNull(secondScenario as Any)
            assertEquals("Test Registration Flow", secondScenario.name)
            assertEquals("Test new user registration", secondScenario.description)
            assertEquals(personaId, secondScenario.personaId)
            assertEquals("https://example.com/register", secondScenario.initialUrl)
            assertEquals(1, secondScenario.objectivesList.size as Any)

            // Verify second scenario objective
            val objective3 = secondScenario.objectivesList[0]
            assertEquals("Fill registration form", objective3.goal)
            assertEquals("Form should accept valid input", objective3.expectation)
        }
}
