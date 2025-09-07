package metisloop.services.scenario.app.api

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.scenario.ScenarioConst
import metisloop.services.scenario.api.ListScenarioRunsRequest
import metisloop.services.scenario.api.ListScenariosRequest
import metisloop.services.scenario.api.StreamScenarioRunRequest
import metisloop.services.scenario.api.listScenarioRunsResponse
import metisloop.services.scenario.api.listScenariosResponse
import metisloop.services.scenario.api.scenarioRunEvents
import metisloop.services.scenario.app.db.ScenarioDaoFactory
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.ext.successStatus
import metisloop.shared.proto.status.StatusErrors

@Suppress("unused")
class ScenarioReadVerticle(daoFactory: ScenarioDaoFactory) : BaseVerticle() {

    private val scenarioDao = daoFactory.createScenarioDao()

    override fun resolveAddress(config: JsonObject): String {
        return ScenarioConst.VerticleAddress.READ_SCENARIO_ADDRESS
    }

    @MessageHandler
    suspend fun onListScenariosRequest(message: Message<ListScenariosRequest>) {
        val request = message.body()
        logInfo("Received request to list scenarios: $request")

        try {
            val scenarioRecords = scenarioDao.findAll()
            val scenarios =
                scenarioRecords.map { record ->
                    val objectives = scenarioDao.findObjectives(record.scenarioId)
                    val lastRun = scenarioDao.findLastRun(record.scenarioId)
                    ScenarioMapper.toProtoScenario(record, objectives, lastRun)
                }

            message.reply(
                listScenariosResponse {
                    this.status = successStatus()
                    this.scenarios.addAll(scenarios)
                }
            )
        } catch (e: Exception) {
            logError("Error listing scenarios", e)
            message.reply(
                listScenariosResponse {
                    this.status = failStatus(StatusErrors.INTERNAL_ERROR_STATUS_ERROR)
                }
            )
        }
    }

    @MessageHandler
    suspend fun onListScenarioRunsRequest(message: Message<ListScenarioRunsRequest>) {
        val request = message.body()
        logInfo("Received request to list scenario runs: $request")

        try {
            val filter = if (request.hasFilter()) request.filter else null
            val runRecords = scenarioDao.findRuns(filter)
            val runs = runRecords.map { ScenarioMapper.toProtoScenarioRun(it) }

            message.reply(
                listScenarioRunsResponse {
                    this.status = successStatus()
                    this.scenarioRuns.addAll(runs)
                }
            )
        } catch (e: Exception) {
            logError("Error listing scenario runs", e)
            message.reply(
                listScenarioRunsResponse {
                    this.status = failStatus(StatusErrors.INTERNAL_ERROR_STATUS_ERROR)
                }
            )
        }
    }

    @MessageHandler
    suspend fun onStreamScenarioRunRequest(message: Message<StreamScenarioRunRequest>) {
        val request = message.body()
        logInfo("Received request to stream scenario run: $request")

        try {
            // TODO: Implement actual scenario run streaming logic
            // This is a placeholder for streaming implementation
            // In reality, this would need to handle streaming differently
            // as this is a synchronous message handler

            message.reply(
                scenarioRunEvents {
                    // Placeholder empty event
                }
            )
        } catch (e: Exception) {
            logError("Error streaming scenario run", e)
            message.reply(
                scenarioRunEvents {
                    // Error event placeholder
                }
            )
        }
    }
}
