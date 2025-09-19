package metisloop.services.scenario.app.api

import io.vertx.core.eventbus.EventBus
import kotlinx.coroutines.flow.Flow
import metisloop.services.scenario.api.CreateScenarioRequest
import metisloop.services.scenario.api.CreateScenarioResponse
import metisloop.services.scenario.api.GetScenarioRequest
import metisloop.services.scenario.api.GetScenarioResponse
import metisloop.services.scenario.api.ListScenarioRunsRequest
import metisloop.services.scenario.api.ListScenarioRunsResponse
import metisloop.services.scenario.api.ListScenariosRequest
import metisloop.services.scenario.api.ListScenariosResponse
import metisloop.services.scenario.api.RunScenarioRequest
import metisloop.services.scenario.api.RunScenarioResponse
import metisloop.services.scenario.api.ScenarioRunEvent
import metisloop.services.scenario.api.ScenarioServiceGrpcKt
import metisloop.services.scenario.api.StreamScenarioRunRequest
import metisloop.services.scenario.api.createScenarioResponse
import metisloop.services.scenario.api.getScenarioResponse
import metisloop.services.scenario.api.listScenarioRunsResponse
import metisloop.services.scenario.api.listScenariosResponse
import metisloop.services.scenario.api.runScenarioResponse
import metisloop.services.scenario.app.ScenarioConst
import metisloop.shared.lib.patterns.sendAndReceive
import metisloop.shared.lib.patterns.serviceStreamSafely

class ScenarioService(val eventBus: EventBus) :
    ScenarioServiceGrpcKt.ScenarioServiceCoroutineImplBase() {

    private val runScenarioAddress = ScenarioConst.VerticleAddress.RUN_SCENARIO_ADDRESS
    private val createScenarioAddress = ScenarioConst.VerticleAddress.CREATE_SCENARIO_ADDRESS
    private val listScenariosAddress = ScenarioConst.VerticleAddress.LIST_SCENARIOS_ADDRESS
    private val listScenarioRunsAddress = ScenarioConst.VerticleAddress.LIST_SCENARIO_RUNS_ADDRESS
    private val streamScenarioRunAddress = ScenarioConst.VerticleAddress.STREAM_SCENARIO_RUN_ADDRESS
    private val getScenarioAddress = ScenarioConst.VerticleAddress.GET_SCENARIO_ADDRESS

    override suspend fun createScenario(request: CreateScenarioRequest): CreateScenarioResponse =
        sendAndReceive(
            eventBus,
            createScenarioAddress,
            request,
            onError = { errorStatus -> createScenarioResponse { this.status = errorStatus } },
        )

    override suspend fun listScenarios(request: ListScenariosRequest): ListScenariosResponse =
        sendAndReceive(
            eventBus,
            listScenariosAddress,
            request,
            onError = { errorStatus -> listScenariosResponse { this.status = errorStatus } },
        )

    override suspend fun getScenario(request: GetScenarioRequest): GetScenarioResponse =
        sendAndReceive(
            eventBus,
            getScenarioAddress,
            request,
            onError = { errorStatus -> getScenarioResponse { this.status = errorStatus } },
        )

    override suspend fun runScenario(request: RunScenarioRequest): RunScenarioResponse =
        sendAndReceive(
            eventBus,
            runScenarioAddress,
            request,
            onError = { errorStatus -> runScenarioResponse { this.status = errorStatus } },
        )

    override suspend fun listScenarioRuns(
        request: ListScenarioRunsRequest
    ): ListScenarioRunsResponse =
        sendAndReceive(
            eventBus,
            listScenarioRunsAddress,
            request,
            onError = { errorStatus -> listScenarioRunsResponse { this.status = errorStatus } },
        )

    override fun streamScenarioRun(request: StreamScenarioRunRequest): Flow<ScenarioRunEvent> =
        serviceStreamSafely(eventBus, targetAddress = streamScenarioRunAddress, request = request)
}
