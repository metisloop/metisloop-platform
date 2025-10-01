package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.scenario.ListScenarioRunsRequest
import metisloop.gateways.metis.api.scenario.listScenarioRunsResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.scenario.api.ListScenarioRunsRequestKt.filter
import metisloop.services.scenario.api.listScenarioRunsRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ListScenarioRunsGateway(context: MetisContext) : BaseVerticle() {

    private val scenarioClient = context.scenarioServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.ScenarioAddress.LIST_SCENARIO_RUNS_ADDRESS)
    }

    @MessageHandler
    suspend fun onListScenarioRunsRequest(message: Message<ListScenarioRunsRequest>) {
        val request = message.body()
        logInfo("Received request to list scenario runs: $request")

        val serviceRequest = listScenarioRunsRequest {
            if (request.hasFilter()) {
                val requestFilter = request.filter
                this.filter = filter {
                    if (requestFilter.hasScenarioId()) {
                        this.scenarioId = requestFilter.scenarioId
                    }
                }
            }
        }

        val response = scenarioClient.listScenarioRuns(message.headers(), serviceRequest)

        message.reply(
            listScenarioRunsResponse {
                this.status = response.status
                this.scenarioRuns.addAll(response.scenarioRunsList.map { asGatewayScenarioRun(it) })
            }
        )
    }
}
