package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlin.collections.forEach
import metisloop.services.scenario.api.ListScenariosRequest
import metisloop.services.scenario.api.ScenarioKt.objective
import metisloop.services.scenario.api.listScenariosResponse
import metisloop.services.scenario.api.scenario
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.app.api.ScenarioMapper.mapScenarioType
import metisloop.services.scenario.db.tables.records.ObjectivesRecord
import metisloop.services.scenario.db.tables.records.ScenariosRecord
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.successStatus

@Suppress("unused")
class ListScenarios(context: ScenarioContext) : BaseVerticle() {

    private val scenarioDao = context.daoFactory.createScenarioDao()
    private val objectiveDao = context.daoFactory.createObjectiveDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(ScenarioConst.VerticleAddress.LIST_SCENARIOS_ADDRESS)
    }

    @MessageHandler
    suspend fun onListScenariosRequest(message: Message<ListScenariosRequest>) {
        val request = message.body()
        logInfo("Received request to list scenarios: $request")

        val scenarioRecords = scenarioDao.findAll()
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

    fun toProtoScenario(record: ScenariosRecord, objectives: List<ObjectivesRecord>) = scenario {
        this.id = record.scenarioId ?: ""
        this.name = record.name ?: ""
        this.description = record.description ?: ""
        this.personaId = record.personaId ?: ""
        this.scenarioType = mapScenarioType(record.scenarioType)
        this.initialUrl = record.initialUrl ?: ""
        record.createdAt?.let { timestamp -> this.createdAt = timestamp.asProtoTimestamp() }
        record.updatedAt?.let { timestamp -> this.updatedAt = timestamp.asProtoTimestamp() }

        // Add objectives using Kotlin DSL
        objectives.forEach { objective ->
            this.objectives.add(
                objective {
                    id = objective.objectiveId ?: ""
                    goal = objective.objectiveGoal ?: ""
                    objective.objectiveAssertion?.let { assertion = it }
                }
            )
        }
    }
}
