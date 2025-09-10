package metisloop.tests.integration.sevice

import io.vertx.junit5.VertxExtension
import metisloop.services.model.api.SubmitGenerationResponseKt.chatResponse
import metisloop.services.scenario.api.CreateScenarioRequest
import metisloop.services.scenario.api.ScenarioType
import metisloop.shared.lib.ext.toJsonStruct
import metisloop.shared.proto.ext.isSuccess
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely
import metisloop.workflow.flows.prompt.template.Step
import metisloop.workflow.flows.prompt.template.StepsResponse
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(VertxExtension::class)
class ScenarioServiceIntegrationTest {

    @Test
    fun `create regression scenario with 3 objectives`() = testSafely { testHarness ->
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

        val scenarioClient = testHarness.createScenarioServiceClient()

        val request =
            CreateScenarioRequest.newBuilder()
                .setName("Regression Test Scenario")
                .setDescription("A comprehensive regression test scenario with multiple objectives")
                .setScenarioType(ScenarioType.SCENARIO_TYPE_REGRESSION)
                .setPersonaId("12345")
                .setInitialUrl("http://example.com")
                .addObjectives(
                    CreateScenarioRequest.Objective.newBuilder()
                        .setGoal("User Authentication")
                        .setExpectation("Verify user login and authentication flows")
                        .build()
                )
                .addObjectives(
                    CreateScenarioRequest.Objective.newBuilder()
                        .setGoal("Data Persistence")
                        .setExpectation("Ensure data is correctly saved and retrieved")
                        .build()
                )
                .addObjectives(
                    CreateScenarioRequest.Objective.newBuilder()
                        .setGoal("API Response Times")
                        .setExpectation(
                            "Validate API endpoints respond within acceptable time limits"
                        )
                        .build()
                )
                .build()

        val response = scenarioClient.createScenario(request)

        Assertions.assertTrue(response.status.isSuccess())
    }
}
