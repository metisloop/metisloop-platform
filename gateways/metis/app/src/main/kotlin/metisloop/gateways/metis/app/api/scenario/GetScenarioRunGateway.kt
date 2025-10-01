package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.scenario.GetScenarioRunRequest
import metisloop.gateways.metis.api.scenario.getScenarioRunResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GetScenarioRunGateway(private val context: MetisContext) : BaseVerticle() {

    private val scenarioClient = context.scenarioServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.ScenarioAddress.GET_SCENARIO_RUN_ADDRESS)
    }

    @MessageHandler
    suspend fun onGetScenarioRunRequest(message: Message<GetScenarioRunRequest>) {
        val request = message.body()
        logInfo("Received request to get scenario run: $request")

        val serviceRequest =
            metisloop.services.scenario.api.getScenarioRunRequest {
                this.scenarioRunId = request.scenarioRunId
            }

        val response = scenarioClient.getScenarioRun(message.headers(), serviceRequest)

        val gatewayResponse =
            if (response.hasScenarioRun()) {
                getScenarioRunResponse {
                    this.status = response.status
                    this.scenarioRun = asGatewayScenarioRun(response.scenarioRun)
                }
            } else {
                getScenarioRunResponse { this.status = response.status }
            }

        message.reply(gatewayResponse)
    }
}
