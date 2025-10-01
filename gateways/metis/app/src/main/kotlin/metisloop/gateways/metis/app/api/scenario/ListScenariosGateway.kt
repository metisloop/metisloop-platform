package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.scenario.ListScenariosRequest
import metisloop.gateways.metis.api.scenario.listScenariosResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.scenario.api.listScenariosRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ListScenariosGateway(context: MetisContext) : BaseVerticle() {

    private val scenarioClient = context.scenarioServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.ScenarioAddress.LIST_SCENARIOS_ADDRESS)
    }

    @MessageHandler
    suspend fun onListScenariosRequest(message: Message<ListScenariosRequest>) {
        val request = message.body()
        logInfo("Received request to list scenarios: $request")

        val response =
            scenarioClient.listScenarios(
                message.headers(),
                listScenariosRequest { this.orgId = request.orgId },
            )

        message.reply(
            listScenariosResponse {
                this.status = response.status
                this.scenarios.addAll(response.scenariosList.map { asGatewayScenario(it) })
            }
        )
    }
}
