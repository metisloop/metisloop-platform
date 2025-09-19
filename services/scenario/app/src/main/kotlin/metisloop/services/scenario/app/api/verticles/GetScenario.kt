package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.scenario.api.GetScenarioRequest
import metisloop.services.scenario.api.ScenarioKt.objective
import metisloop.services.scenario.api.getScenarioResponse
import metisloop.services.scenario.api.scenario
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.app.api.ScenarioMapper.mapScenarioType
import metisloop.services.scenario.db.tables.records.ObjectivesRecord
import metisloop.services.scenario.db.tables.records.ScenariosRecord
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GetScenario(context: ScenarioContext) : BaseVerticle() {

    private val scenarioDao = context.daoFactory.createScenarioDao()
    private val objectiveDao = context.daoFactory.createObjectiveDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(ScenarioConst.VerticleAddress.GET_SCENARIO_ADDRESS)
    }

    @MessageHandler
    suspend fun onGetScenarioRequest(message: Message<GetScenarioRequest>) {
        val request = message.body()
        val scenarioId = request.scenarioId

        logInfo("Received request to get scenario: $scenarioId")

        // Validate scenario ID format (basic validation)
        if (scenarioId.isBlank()) {
            throw ValidationException("Scenario ID cannot be blank")
        }

        // Find scenario by ID
        val scenarioRecord =
            scenarioDao.findByScenarioId(scenarioId)
                ?: throw NotFoundException("Scenario not found with ID: $scenarioId")

        // Get objectives for this scenario
        val objectives = objectiveDao.findByScenarioId(scenarioId)

        // Convert to proto scenario
        val protoScenario = toProtoScenario(scenarioRecord, objectives)

        message.reply(
            getScenarioResponse {
                this.status = successStatus()
                this.scenarios = protoScenario
            }
        )
    }

    private fun toProtoScenario(record: ScenariosRecord, objectives: List<ObjectivesRecord>) =
        scenario {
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
