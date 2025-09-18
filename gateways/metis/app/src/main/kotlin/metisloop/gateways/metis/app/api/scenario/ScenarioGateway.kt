package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.EventBus
import kotlinx.coroutines.flow.Flow
import metisloop.gateways.metis.api.CreateScenarioRequest
import metisloop.gateways.metis.api.CreateScenarioResponse
import metisloop.gateways.metis.api.ListScenarioRunsRequest
import metisloop.gateways.metis.api.ListScenarioRunsResponse
import metisloop.gateways.metis.api.ListScenariosRequest
import metisloop.gateways.metis.api.ListScenariosResponse
import metisloop.gateways.metis.api.RunScenarioRequest
import metisloop.gateways.metis.api.RunScenarioResponse
import metisloop.gateways.metis.api.ScenarioGatewayGrpcKt
import metisloop.gateways.metis.api.ScenarioRunEvent
import metisloop.gateways.metis.api.StreamScenarioRunRequest
import metisloop.gateways.metis.api.createScenarioResponse
import metisloop.gateways.metis.api.listScenarioRunsResponse
import metisloop.gateways.metis.api.listScenariosResponse
import metisloop.gateways.metis.api.runScenarioResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.shared.lib.patterns.serviceSendAndReceive
import metisloop.shared.lib.patterns.serviceStreamSafely

class ScenarioGateway(val eventBus: EventBus) :
    ScenarioGatewayGrpcKt.ScenarioGatewayCoroutineImplBase() {

    private val createScenarioAddress = MetisConst.ScenarioAddress.CREATE_SCENARIO_ADDRESS
    private val runScenarioAddress = MetisConst.ScenarioAddress.RUN_SCENARIO_ADDRESS
    private val listScenariosAddress = MetisConst.ScenarioAddress.LIST_SCENARIOS_ADDRESS
    private val listScenarioRunsAddress = MetisConst.ScenarioAddress.LIST_SCENARIO_RUNS_ADDRESS
    private val streamScenarioRunAddress = MetisConst.ScenarioAddress.STREAM_SCENARIO_RUN_ADDRESS

    override suspend fun createScenario(request: CreateScenarioRequest): CreateScenarioResponse =
        serviceSendAndReceive(
            eventBus,
            createScenarioAddress,
            request,
            onError = { errorStatus -> createScenarioResponse { this.status = errorStatus } },
        )

    override suspend fun runScenario(request: RunScenarioRequest): RunScenarioResponse =
        serviceSendAndReceive(
            eventBus,
            runScenarioAddress,
            request,
            onError = { errorStatus -> runScenarioResponse { this.status = errorStatus } },
        )

    override suspend fun listScenarios(request: ListScenariosRequest): ListScenariosResponse =
        serviceSendAndReceive(
            eventBus,
            listScenariosAddress,
            request,
            onError = { errorStatus -> listScenariosResponse { this.status = errorStatus } },
        )

    override suspend fun listScenarioRuns(
        request: ListScenarioRunsRequest
    ): ListScenarioRunsResponse =
        serviceSendAndReceive(
            eventBus,
            listScenarioRunsAddress,
            request,
            onError = { errorStatus -> listScenarioRunsResponse { this.status = errorStatus } },
        )

    override fun streamScenarioRun(request: StreamScenarioRunRequest): Flow<ScenarioRunEvent> =
        serviceStreamSafely(eventBus, targetAddress = streamScenarioRunAddress, request = request)
}
