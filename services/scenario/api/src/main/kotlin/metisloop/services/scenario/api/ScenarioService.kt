package metisloop.services.scenario.api

import io.grpc.stub.StreamObserver
import io.vertx.core.MultiMap
import metisloop.shared.lib.ext.requireSuccess

class ScenarioService(private val client: ScenarioServiceClient) {

    fun createScenario(
        busHeaders: MultiMap,
        name: String,
        description: String,
        personaId: String,
        initialUrl: String,
        objectives: List<CreateScenarioRequest.Objective>,
    ): String {
        val response =
            client.createScenario(
                busHeaders,
                createScenarioRequest {
                    this.name = name
                    this.description = description
                    this.personaId = personaId
                    this.initialUrl = initialUrl
                    this.objectives.addAll(objectives)
                },
            )
        response.status.requireSuccess("CreateScenario failed")
        return response.id
    }

    fun runScenario(busHeaders: MultiMap, scenarioId: String): String {
        val response =
            client.runScenario(busHeaders, runScenarioRequest { this.scenarioId = scenarioId })
        response.status.requireSuccess("RunScenario failed")
        return response.id
    }

    fun listScenarios(busHeaders: MultiMap): List<Scenario> {
        val response = client.listScenarios(busHeaders, listScenariosRequest {})
        response.status.requireSuccess("ListScenarios failed")
        return response.scenariosList
    }

    fun listScenarioRuns(
        busHeaders: MultiMap,
        filter: ListScenarioRunsRequest.Filter? = null,
    ): List<ScenarioRun> {
        val response =
            client.listScenarioRuns(
                busHeaders,
                listScenarioRunsRequest { filter?.let { this.filter = it } },
            )
        response.status.requireSuccess("ListScenarioRuns failed")
        return response.scenarioRunsList
    }

    fun streamScenarioRun(
        busHeaders: MultiMap,
        runId: String,
        observer: StreamObserver<ScenarioRunEvent>,
    ) {
        client.streamScenarioRun(
            busHeaders,
            streamScenarioRunRequest { this.runId = runId },
            observer,
        )
    }
}
