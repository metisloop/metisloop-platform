package metisloop.services.scenario.app.api

import io.vertx.core.eventbus.EventBus
import kotlinx.coroutines.flow.Flow
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.api.CreateScenarioRequest
import metisloop.services.scenario.api.CreateScenarioResponse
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
import metisloop.services.scenario.api.listScenarioRunsResponse
import metisloop.services.scenario.api.listScenariosResponse
import metisloop.services.scenario.api.runScenarioResponse
import metisloop.shared.lib.patterns.sendAndReceiveSafely
import metisloop.shared.lib.patterns.streamSafely
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.status.StatusErrors.INTERNAL_ERROR_STATUS_ERROR

class ScenarioService(val eventBus: EventBus) :
    ScenarioServiceGrpcKt.ScenarioServiceCoroutineImplBase() {

    private val runScenarioAddress = ScenarioConst.VerticleAddress.RUN_SCENARIO_ADDRESS
    private val createScenarioAddress = ScenarioConst.VerticleAddress.CREATE_SCENARIO_ADDRESS
    private val listScenariosAddress = ScenarioConst.VerticleAddress.LIST_SCENARIOS_ADDRESS
    private val listScenarioRunsAddress = ScenarioConst.VerticleAddress.LIST_SCENARIO_RUNS_ADDRESS
    private val streamScenarioRunAddress = ScenarioConst.VerticleAddress.STREAM_SCENARIO_RUN_ADDRESS

    override suspend fun createScenario(request: CreateScenarioRequest): CreateScenarioResponse =
        sendAndReceiveSafely(
            eventBus,
            createScenarioAddress,
            request,
            onError = { error ->
                createScenarioResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun listScenarios(request: ListScenariosRequest): ListScenariosResponse =
        sendAndReceiveSafely(
            eventBus,
            listScenariosAddress,
            request,
            onError = { error ->
                listScenariosResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun runScenario(request: RunScenarioRequest): RunScenarioResponse =
        sendAndReceiveSafely(
            eventBus,
            runScenarioAddress,
            request,
            onError = { error ->
                runScenarioResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun listScenarioRuns(
        request: ListScenarioRunsRequest
    ): ListScenarioRunsResponse =
        sendAndReceiveSafely(
            eventBus,
            listScenarioRunsAddress,
            request,
            onError = { error ->
                listScenarioRunsResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override fun streamScenarioRun(request: StreamScenarioRunRequest): Flow<ScenarioRunEvent> =
        streamSafely(eventBus, targetAddress = streamScenarioRunAddress, request = request)
}
