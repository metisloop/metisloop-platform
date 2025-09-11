package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.scenario.ScenarioConst
import metisloop.services.scenario.api.ListScenariosRequest
import metisloop.services.scenario.api.listScenariosResponse
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.app.mapping.ScenarioMapper
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.successStatus

@Suppress("unused")
class ListScenariosVerticle(context: ScenarioContext) : BaseVerticle() {

    private val scenarioDao = context.daoFactory.createScenarioDao()
    private val objectiveDao = context.daoFactory.createObjectiveDao()

    override fun resolveAddress(config: JsonObject): String {
        return ScenarioConst.VerticleAddress.LIST_SCENARIOS_ADDRESS
    }

    @MessageHandler
    suspend fun onListScenariosRequest(message: Message<ListScenariosRequest>) {
        val request = message.body()
        logInfo("Received request to list scenarios: $request")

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
    }
}
