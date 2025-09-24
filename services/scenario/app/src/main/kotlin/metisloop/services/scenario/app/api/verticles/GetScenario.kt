package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.scenario.api.GetScenarioRequest
import metisloop.services.scenario.api.getScenarioResponse
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.app.api.ScenarioMapper.toProtoScenario
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GetScenario(context: ScenarioContext) : BaseVerticle() {

    private val scenarioDao = context.daoFactory.createScenarioDao()
    private val objectiveDao = context.daoFactory.createObjectivesDao()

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
}
