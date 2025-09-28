package metisloop.services.scenario.app.api

import kotlinx.coroutines.flow.Flow
import metisloop.services.scenario.api.CreateScenarioRequest
import metisloop.services.scenario.api.CreateScenarioResponse
import metisloop.services.scenario.api.GetScenarioRequest
import metisloop.services.scenario.api.GetScenarioResponse
import metisloop.services.scenario.api.GetScenarioRunRequest
import metisloop.services.scenario.api.GetScenarioRunResponse
import metisloop.services.scenario.api.ListScenarioRunsRequest
import metisloop.services.scenario.api.ListScenarioRunsResponse
import metisloop.services.scenario.api.ListScenariosRequest
import metisloop.services.scenario.api.ListScenariosResponse
import metisloop.services.scenario.api.PreviewObjectivesRequest
import metisloop.services.scenario.api.PreviewObjectivesResponse
import metisloop.services.scenario.api.RunScenarioRequest
import metisloop.services.scenario.api.RunScenarioResponse
import metisloop.services.scenario.api.ScenarioRunEvent
import metisloop.services.scenario.api.ScenarioServiceGrpcKt
import metisloop.services.scenario.api.StreamScenarioRunRequest
import metisloop.services.scenario.api.createScenarioResponse
import metisloop.services.scenario.api.getScenarioResponse
import metisloop.services.scenario.api.getScenarioRunResponse
import metisloop.services.scenario.api.listScenarioRunsResponse
import metisloop.services.scenario.api.listScenariosResponse
import metisloop.services.scenario.api.previewObjectivesResponse
import metisloop.services.scenario.api.runScenarioResponse
import metisloop.services.scenario.app.ScenarioConst
import metisloop.shared.lib.service.ServiceRouter

class ScenarioService(val router: ServiceRouter) :
    ScenarioServiceGrpcKt.ScenarioServiceCoroutineImplBase() {

    override suspend fun createScenario(request: CreateScenarioRequest): CreateScenarioResponse =
        router.authRequest(
            ScenarioConst.VerticleAddress.CREATE_SCENARIO_ADDRESS,
            request,
            onError = { errorStatus -> createScenarioResponse { this.status = errorStatus } },
        )

    override suspend fun listScenarios(request: ListScenariosRequest): ListScenariosResponse =
        router.authRequest(
            ScenarioConst.VerticleAddress.LIST_SCENARIOS_ADDRESS,
            request,
            onError = { errorStatus -> listScenariosResponse { this.status = errorStatus } },
        )

    override suspend fun getScenario(request: GetScenarioRequest): GetScenarioResponse =
        router.authRequest(
            ScenarioConst.VerticleAddress.GET_SCENARIO_ADDRESS,
            request,
            onError = { errorStatus -> getScenarioResponse { this.status = errorStatus } },
        )

    override suspend fun runScenario(request: RunScenarioRequest): RunScenarioResponse =
        router.authRequest(
            ScenarioConst.VerticleAddress.RUN_SCENARIO_ADDRESS,
            request,
            onError = { errorStatus -> runScenarioResponse { this.status = errorStatus } },
        )

    override suspend fun listScenarioRuns(
        request: ListScenarioRunsRequest
    ): ListScenarioRunsResponse =
        router.authRequest(
            ScenarioConst.VerticleAddress.LIST_SCENARIO_RUNS_ADDRESS,
            request,
            onError = { errorStatus -> listScenarioRunsResponse { this.status = errorStatus } },
        )

    override suspend fun getScenarioRun(request: GetScenarioRunRequest): GetScenarioRunResponse =
        router.authRequest(
            ScenarioConst.VerticleAddress.GET_SCENARIO_RUN_ADDRESS,
            request,
            onError = { errorStatus -> getScenarioRunResponse { this.status = errorStatus } },
        )

    override fun streamScenarioRun(request: StreamScenarioRunRequest): Flow<ScenarioRunEvent> =
        router.authStream(ScenarioConst.VerticleAddress.STREAM_SCENARIO_RUN_ADDRESS, request)

    override suspend fun previewObjectives(
        request: PreviewObjectivesRequest
    ): PreviewObjectivesResponse =
        router.authRequest(
            ScenarioConst.VerticleAddress.PREVIEW_OBJECTIVES_ADDRESS,
            request,
            onError = { errorStatus -> previewObjectivesResponse { this.status = errorStatus } },
        )
}
