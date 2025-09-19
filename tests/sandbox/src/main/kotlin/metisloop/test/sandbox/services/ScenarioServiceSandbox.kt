package metisloop.test.sandbox.services

import io.vertx.core.MultiMap
import metisloop.services.scenario.api.CreateScenarioRequest
import metisloop.shared.lib.SharedConst
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely

fun main() = testSafely {
    val dbCredentials = it.startDatabase()

    it.startScenarioService(
        metisloop.test.shared.SCENARIO_SERVICE_PORT,
        createDbConfigStore(dbCredentials),
    )

    val service = it.createScenarioServiceClient().service()

    val busHeaders = MultiMap.caseInsensitiveMultiMap()
    busHeaders.set(SharedConst.BusHeader.USER_ID, "test-user-id")

    // Create objectives for the scenario
    val objectives =
        listOf(
            CreateScenarioRequest.Objective.newBuilder()
                .setGoal("Navigate to login page")
                .setAssertion("Login form should be visible")
                .build(),
            CreateScenarioRequest.Objective.newBuilder()
                .setGoal("Enter valid credentials")
                .setAssertion("User should be redirected to dashboard")
                .build(),
        )

    // Create a test scenario
    val scenarioId =
        service.createScenario(
            busHeaders,
            name = "Test Login Flow",
            description = "A user tries to log in with valid credentials",
            personaId = "test-persona-id",
            initialUrl = "https://example.com/login",
            objectives = objectives,
        )
    println("Created scenario with ID: $scenarioId")

    // List all scenarios
    val scenarios = service.listScenarios(busHeaders)
    println("Total scenarios: ${scenarios.size}")
    scenarios.forEach { scenario -> println("Scenario: ${scenario.name} (ID: ${scenario.id})") }

    // Run the scenario
    val runId = service.runScenario(busHeaders, scenarioId)
    println("Started scenario run with ID: $runId")

    // List scenario runs
    val runs = service.listScenarioRuns(busHeaders)
    println("Total scenario runs: ${runs.size}")
    runs.forEach { run -> println("Run: ${run.id} (Status: ${run.status})") }
}
