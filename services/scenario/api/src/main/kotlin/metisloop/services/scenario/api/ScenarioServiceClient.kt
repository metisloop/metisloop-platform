package metisloop.services.scenario.api

import io.grpc.stub.StreamObserver
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.shared.lib.app.AppClient

class ScenarioServiceClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject =
        config.getJsonObject("services").getJsonObject("scenario")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private val scenarioService: ScenarioServiceGrpc.ScenarioServiceBlockingStub =
        ScenarioServiceGrpc.newBlockingStub(channel)

    private val scenarioStreamService: ScenarioServiceGrpc.ScenarioServiceStub =
        ScenarioServiceGrpc.newStub(channel)

    fun createScenario(request: CreateScenarioRequest): CreateScenarioResponse =
        scenarioService.createScenario(request)

    fun listScenarios(request: ListScenariosRequest): ListScenariosResponse =
        scenarioService.listScenarios(request)

    fun getScenario(request: GetScenarioRequest): GetScenarioResponse =
        scenarioService.getScenario(request)

    fun runScenario(request: RunScenarioRequest): RunScenarioResponse =
        scenarioService.runScenario(request)

    fun listScenarioRuns(request: ListScenarioRunsRequest): ListScenarioRunsResponse =
        scenarioService.listScenarioRuns(request)

    fun streamScenarioRun(
        request: StreamScenarioRunRequest,
        observer: StreamObserver<ScenarioRunEvent>,
    ) = scenarioStreamService.streamScenarioRun(request, observer)

    fun service() = ScenarioService(this)
}
