package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.scenario.api.ListScenariosRequest
import metisloop.services.scenario.api.listScenariosResponse
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.app.api.ScenarioMapper.toProtoScenario
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ListScenarios(context: ScenarioContext) : BaseVerticle() {

    private val scenarioDao = context.daoFactory.createScenarioDao()
    private val objectiveDao = context.daoFactory.createObjectivesDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(ScenarioConst.VerticleAddress.LIST_SCENARIOS_ADDRESS)
    }

    @MessageHandler
    suspend fun onListScenariosRequest(message: Message<ListScenariosRequest>) {
        val request = message.body()
        logInfo("Received request to list scenarios: $request")

        if (request.orgId.isNullOrBlank()) {
            throw ValidationException("org id is required")
        }

        val scenarioRecords = scenarioDao.findAllByOrgId(request.orgId)
        val scenarios =
            scenarioRecords.map { record ->
                val objectives = objectiveDao.findByScenarioId(record.scenarioId ?: "")
                toProtoScenario(record, objectives)
            }

        message.reply(
            listScenariosResponse {
                this.status = successStatus()
                this.scenarios.addAll(scenarios)
            }
        )
    }
}
