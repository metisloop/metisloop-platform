package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.scenario.GetScenarioRequest
import metisloop.gateways.metis.api.scenario.getScenarioResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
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
            scenarioClient.getScenario(
                message.headers(),
                getScenarioRequest { this.scenarioId = request.scenarioId },
            )

        message.reply(
            getScenarioResponse {
                this.status = response.status
                if (response.hasScenarios()) {
                    this.scenarios = asGatewayScenario(response.scenarios)
                }
            }
        )
    }
}
