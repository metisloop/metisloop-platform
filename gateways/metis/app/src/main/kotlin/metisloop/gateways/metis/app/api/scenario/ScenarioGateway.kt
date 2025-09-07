package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.EventBus
import kotlinx.coroutines.flow.Flow
import metisloop.gateways.metis.MetisConst
import metisloop.gateways.metis.api.CreateScenarioRequest
import metisloop.gateways.metis.api.CreateScenarioResponse
import metisloop.gateways.metis.api.ListScenarioRunsRequest
import metisloop.gateways.metis.api.ListScenarioRunsResponse
import metisloop.gateways.metis.api.ListScenariosRequest
import metisloop.gateways.metis.api.ListScenariosResponse
import metisloop.gateways.metis.api.RunScenarioRequest
import metisloop.gateways.metis.api.RunScenarioResponse
import metisloop.gateways.metis.api.ScenarioGatewayGrpcKt
import metisloop.gateways.metis.api.ScenarioRunEvents
import metisloop.gateways.metis.api.StreamScenarioRunRequest
import metisloop.gateways.metis.api.createScenarioResponse
import metisloop.gateways.metis.api.listScenarioRunsResponse
import metisloop.gateways.metis.api.listScenariosResponse
import metisloop.gateways.metis.api.runScenarioResponse
import metisloop.gateways.metis.api.scenarioRunEvents
import metisloop.shared.lib.verticle.sendAndReceiveSafely
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.status.StatusErrors.INTERNAL_ERROR_STATUS_ERROR

class ScenarioGateway(val eventBus: EventBus) :
    ScenarioGatewayGrpcKt.ScenarioGatewayCoroutineImplBase() {

    private val writeScenarioAddress = MetisConst.VerticleAddress.WRITE_SCENARIO_ADDRESS
    private val readScenarioAddress = MetisConst.VerticleAddress.READ_SCENARIO_ADDRESS

    override suspend fun createScenario(request: CreateScenarioRequest): CreateScenarioResponse =
        sendAndReceiveSafely(
            eventBus,
            writeScenarioAddress,
            request,
            onError = { error ->
                createScenarioResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun runScenario(request: RunScenarioRequest): RunScenarioResponse =
        sendAndReceiveSafely(
            eventBus,
            writeScenarioAddress,
            request,
            onError = { error ->
                runScenarioResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun listScenarios(request: ListScenariosRequest): ListScenariosResponse =
        sendAndReceiveSafely(
            eventBus,
            readScenarioAddress,
            request,
            onError = { error ->
                listScenariosResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun listScenarioRuns(
        request: ListScenarioRunsRequest
    ): ListScenarioRunsResponse =
        sendAndReceiveSafely(
            eventBus,
            readScenarioAddress,
            request,
            onError = { error ->
                listScenarioRunsResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override fun streamScenarioRun(request: StreamScenarioRunRequest): Flow<ScenarioRunEvents> {
        // TODO: Implement actual streaming logic
        // This should stream real-time and historical events for a scenario run
        // For now, return a placeholder flow
        return kotlinx.coroutines.flow.flow {
            // Placeholder: emit a single event
            emit(
                scenarioRunEvents {
                    // Empty event for now
                }
            )
        }
    }
}
