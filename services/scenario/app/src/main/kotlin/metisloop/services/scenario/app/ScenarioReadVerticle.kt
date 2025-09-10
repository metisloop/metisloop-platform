package metisloop.services.scenario.app

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.scenario.ScenarioConst
import metisloop.services.scenario.api.ListScenarioRunsRequest
import metisloop.services.scenario.api.ListScenariosRequest
import metisloop.services.scenario.api.ScenarioRun
import metisloop.services.scenario.api.listScenarioRunsResponse
import metisloop.services.scenario.api.listScenariosResponse
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.ext.successStatus
import metisloop.shared.proto.status.StatusErrors

@Suppress("unused")
class ScenarioReadVerticle(context: ScenarioContext) : BaseVerticle() {

    private val scenarioDao = context.daoFactory.createScenarioDao()
    private val objectiveDao = context.daoFactory.createObjectiveDao()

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
                    val objectives = objectiveDao.findByScenarioId(record.scenarioId ?: "")
                    ScenarioMapper.toProtoScenario(record, objectives)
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
            // TODO: Implement scenario runs functionality
            val runs = emptyList<ScenarioRun>()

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
}
