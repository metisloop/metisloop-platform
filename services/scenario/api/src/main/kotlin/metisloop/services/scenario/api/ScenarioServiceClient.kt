package metisloop.services.scenario.api

import io.grpc.stub.StreamObserver
import io.vertx.core.MultiMap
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

    fun createScenario(
        busHeaders: MultiMap,
        request: CreateScenarioRequest,
    ): CreateScenarioResponse = withBlockingRetry {
        withHeaders(scenarioService, busHeaders).createScenario(request)
    }

    fun listScenarios(busHeaders: MultiMap, request: ListScenariosRequest): ListScenariosResponse =
        withBlockingRetry {
            withHeaders(scenarioService, busHeaders).listScenarios(request)
        }

    fun getScenario(busHeaders: MultiMap, request: GetScenarioRequest): GetScenarioResponse =
        withBlockingRetry {
            withHeaders(scenarioService, busHeaders).getScenario(request)
        }

    fun runScenario(busHeaders: MultiMap, request: RunScenarioRequest): RunScenarioResponse =
        withBlockingRetry {
            withHeaders(scenarioService, busHeaders).runScenario(request)
        }

    fun listScenarioRuns(
        busHeaders: MultiMap,
        request: ListScenarioRunsRequest,
    ): ListScenarioRunsResponse = withBlockingRetry {
        withHeaders(scenarioService, busHeaders).listScenarioRuns(request)
    }

    fun getScenarioRun(
        busHeaders: MultiMap,
        request: GetScenarioRunRequest,
    ): GetScenarioRunResponse = withBlockingRetry {
        withHeaders(scenarioService, busHeaders).getScenarioRun(request)
    }

    fun streamScenarioRun(
        busHeaders: MultiMap,
        request: StreamScenarioRunRequest,
        observer: StreamObserver<ScenarioRunEvent>,
    ) = withBlockingRetry {
        withHeaders(scenarioStreamService, busHeaders).streamScenarioRun(request, observer)
    }

    fun previewObjectives(
        busHeaders: MultiMap,
        request: PreviewObjectivesRequest,
    ): PreviewObjectivesResponse = withBlockingRetry {
        withHeaders(scenarioService, busHeaders).previewObjectives(request)
    }

    fun service() = ScenarioService(this)
}
