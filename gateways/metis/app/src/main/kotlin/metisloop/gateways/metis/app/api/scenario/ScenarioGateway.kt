package metisloop.gateways.metis.app.api.scenario

import kotlinx.coroutines.flow.Flow
import metisloop.gateways.metis.api.CreateScenarioRequest
import metisloop.gateways.metis.api.CreateScenarioResponse
import metisloop.gateways.metis.api.GetScenarioRequest
import metisloop.gateways.metis.api.GetScenarioResponse
import metisloop.gateways.metis.api.GetScenarioRunRequest
import metisloop.gateways.metis.api.GetScenarioRunResponse
import metisloop.gateways.metis.api.ListScenarioRunsRequest
import metisloop.gateways.metis.api.ListScenarioRunsResponse
import metisloop.gateways.metis.api.ListScenariosRequest
import metisloop.gateways.metis.api.ListScenariosResponse
import metisloop.gateways.metis.api.PreviewObjectivesRequest
import metisloop.gateways.metis.api.PreviewObjectivesResponse
import metisloop.gateways.metis.api.RunScenarioRequest
import metisloop.gateways.metis.api.RunScenarioResponse
import metisloop.gateways.metis.api.ScenarioGatewayGrpcKt
import metisloop.gateways.metis.api.ScenarioRunEvent
import metisloop.gateways.metis.api.StreamScenarioRunRequest
import metisloop.gateways.metis.api.createScenarioResponse
import metisloop.gateways.metis.api.getScenarioResponse
import metisloop.gateways.metis.api.getScenarioRunResponse
import metisloop.gateways.metis.api.listScenarioRunsResponse
import metisloop.gateways.metis.api.listScenariosResponse
import metisloop.gateways.metis.api.previewObjectivesResponse
import metisloop.gateways.metis.api.runScenarioResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.shared.lib.service.ServiceRouter

class ScenarioGateway(private val router: ServiceRouter) :
    ScenarioGatewayGrpcKt.ScenarioGatewayCoroutineImplBase() {

    private val createScenarioAddress = MetisConst.ScenarioAddress.CREATE_SCENARIO_ADDRESS
    private val runScenarioAddress = MetisConst.ScenarioAddress.RUN_SCENARIO_ADDRESS
    private val listScenariosAddress = MetisConst.ScenarioAddress.LIST_SCENARIOS_ADDRESS
    private val listScenarioRunsAddress = MetisConst.ScenarioAddress.LIST_SCENARIO_RUNS_ADDRESS
    private val streamScenarioRunAddress = MetisConst.ScenarioAddress.STREAM_SCENARIO_RUN_ADDRESS
    private val getScenarioAddress = MetisConst.ScenarioAddress.GET_SCENARIO_ADDRESS
    private val getScenarioRunAddress = MetisConst.ScenarioAddress.GET_SCENARIO_RUN_ADDRESS
    private val previewObjectivesAddress = MetisConst.ScenarioAddress.PREVIEW_OBJECTIVES_ADDRESS

    override suspend fun createScenario(request: CreateScenarioRequest): CreateScenarioResponse =
        router.authRequest(
            createScenarioAddress,
            request,
            onError = { errorStatus -> createScenarioResponse { this.status = errorStatus } },
        )

    override suspend fun runScenario(request: RunScenarioRequest): RunScenarioResponse =
        router.authRequest(
            runScenarioAddress,
            request,
            onError = { errorStatus -> runScenarioResponse { this.status = errorStatus } },
        )

    override suspend fun listScenarios(request: ListScenariosRequest): ListScenariosResponse =
        router.authRequest(
            listScenariosAddress,
            request,
            onError = { errorStatus -> listScenariosResponse { this.status = errorStatus } },
        )

    override suspend fun getScenario(request: GetScenarioRequest): GetScenarioResponse =
        router.authRequest(
            getScenarioAddress,
            request,
            onError = { errorStatus -> getScenarioResponse { this.status = errorStatus } },
        )

    override suspend fun listScenarioRuns(
        request: ListScenarioRunsRequest
    ): ListScenarioRunsResponse =
        router.authRequest(
            listScenarioRunsAddress,
            request,
            onError = { errorStatus -> listScenarioRunsResponse { this.status = errorStatus } },
        )

    override suspend fun getScenarioRun(request: GetScenarioRunRequest): GetScenarioRunResponse =
        router.authRequest(
            getScenarioRunAddress,
            request,
            onError = { errorStatus -> getScenarioRunResponse { this.status = errorStatus } },
        )

    override fun streamScenarioRun(request: StreamScenarioRunRequest): Flow<ScenarioRunEvent> =
        router.authStream(targetAddress = streamScenarioRunAddress, request = request)

    override suspend fun previewObjectives(
        request: PreviewObjectivesRequest
    ): PreviewObjectivesResponse =
        router.authRequest(
            previewObjectivesAddress,
            request,
            onError = { errorStatus -> previewObjectivesResponse { this.status = errorStatus } },
        )
}
