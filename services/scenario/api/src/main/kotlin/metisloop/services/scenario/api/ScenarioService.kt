package metisloop.services.scenario.api

import io.grpc.stub.StreamObserver
import metisloop.shared.proto.ext.requireSuccess

class ScenarioService(private val client: ScenarioServiceClient) {

    fun createScenario(
        name: String,
        description: String,
        personaId: String,
        initialUrl: String,
        objectives: List<CreateScenarioRequest.Objective>,
    ): String {
        val response =
            client.createScenario(
                createScenarioRequest {
                    this.name = name
                    this.description = description
                    this.personaId = personaId
                    this.initialUrl = initialUrl
                    this.objectives.addAll(objectives)
                }
            )
        response.status.requireSuccess("CreateScenario failed")
        return response.id
    }

    fun runScenario(scenarioId: String): String {
        val response = client.runScenario(runScenarioRequest { this.scenarioId = scenarioId })
        response.status.requireSuccess("RunScenario failed")
        return response.id
    }

    fun listScenarios(): List<Scenario> {
        val response = client.listScenarios(listScenariosRequest {})
        response.status.requireSuccess("ListScenarios failed")
        return response.scenariosList
    }

    fun listScenarioRuns(filter: ListScenarioRunsRequest.Filter? = null): List<ScenarioRun> {
        val response =
            client.listScenarioRuns(listScenarioRunsRequest { filter?.let { this.filter = it } })
        response.status.requireSuccess("ListScenarioRuns failed")
        return response.scenarioRunsList
    }

    fun streamScenarioRun(runId: String, observer: StreamObserver<ScenarioRunEvents>) {
        client.streamScenarioRun(streamScenarioRunRequest { this.runId = runId }, observer)
    }
}
