package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.GetScenarioRequest
import metisloop.gateways.metis.api.ScenarioKt.objective
import metisloop.gateways.metis.api.getScenarioResponse
import metisloop.gateways.metis.api.scenario
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.scenario.api.Scenario
import metisloop.services.scenario.api.getScenarioRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GetScenarioGateway(context: MetisContext) : BaseVerticle() {

    private val scenarioClient = context.scenarioServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.ScenarioAddress.GET_SCENARIO_ADDRESS)
    }

    @MessageHandler
    suspend fun onGetScenarioRequest(message: Message<GetScenarioRequest>) {
        val request = message.body()
        logInfo("Received request to get scenario: ${request.scenarioId}")

        val response =
            scenarioClient.getScenario(getScenarioRequest { this.scenarioId = request.scenarioId })

        message.reply(
            getScenarioResponse {
                this.status = response.status
                if (response.hasScenarios()) {
                    this.scenarios = asGatewayScenario(response.scenarios)
                }
            }
        )
    }

    fun asGatewayScenario(scenario: Scenario) = scenario {
        this.id = scenario.id
        this.name = scenario.name
        this.description = scenario.description
        this.personaId = scenario.personaId
        this.scenarioType = asGatewayScenarioType(scenario.scenarioType)
        this.initialUrl = scenario.initialUrl
        this.objectives.addAll(scenario.objectivesList.map { asGatewayObjective(it) })
        this.createdAt = scenario.createdAt
        this.updatedAt = scenario.updatedAt
        if (scenario.hasLastRun()) {
            this.lastRun = asGatewayScenarioRun(scenario.lastRun)
        }
    }

    fun asGatewayObjective(objective: Scenario.Objective) = objective {
        id = objective.id
        goal = objective.goal
        if (objective.hasAssertion()) {
            assertion = objective.assertion
        }
    }
}
