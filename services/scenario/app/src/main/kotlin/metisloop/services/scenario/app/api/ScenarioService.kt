package metisloop.services.scenario.app.api

import io.vertx.core.eventbus.EventBus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import metisloop.services.scenario.ScenarioConst
import metisloop.services.scenario.api.CreateScenarioRequest
import metisloop.services.scenario.api.CreateScenarioResponse
import metisloop.services.scenario.api.ListScenarioRunsRequest
import metisloop.services.scenario.api.ListScenarioRunsResponse
import metisloop.services.scenario.api.ListScenariosRequest
import metisloop.services.scenario.api.ListScenariosResponse
import metisloop.services.scenario.api.RunScenarioRequest
import metisloop.services.scenario.api.RunScenarioResponse
import metisloop.services.scenario.api.ScenarioRunEvents
import metisloop.services.scenario.api.ScenarioServiceGrpcKt
import metisloop.services.scenario.api.StreamScenarioRunRequest
import metisloop.services.scenario.api.createScenarioResponse
import metisloop.services.scenario.api.listScenarioRunsResponse
import metisloop.services.scenario.api.listScenariosResponse
import metisloop.services.scenario.api.runScenarioResponse
import metisloop.services.scenario.api.scenarioRunEvents
import metisloop.shared.lib.patterns.sendAndReceiveSafely
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.status.StatusErrors.INTERNAL_ERROR_STATUS_ERROR

class ScenarioService(val eventBus: EventBus) :
    ScenarioServiceGrpcKt.ScenarioServiceCoroutineImplBase() {

    private val runScenarioAddress = ScenarioConst.VerticleAddress.RUN_SCENARIO_ADDRESS
    private val createScenarioAddress = ScenarioConst.VerticleAddress.CREATE_SCENARIO_ADDRESS
    private val readScenarioAddress = ScenarioConst.VerticleAddress.READ_SCENARIO_ADDRESS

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
            readScenarioAddress,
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
        return flow {
            // Placeholder: emit a single event
            emit(
                scenarioRunEvents {
                    // Empty event for now
                }
            )
        }
    }
}
