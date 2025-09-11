package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.CreateScenarioRequest
import metisloop.gateways.metis.api.createScenarioResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class CreateScenarioGateway(context: MetisContext) : BaseVerticle() {

    private val scenarioClient = context.scenarioServiceClient

    override fun resolveAddress(config: JsonObject): String {
        return MetisConst.ScenarioAddress.CREATE_SCENARIO_ADDRESS
    }

    @MessageHandler
    fun onCreateScenarioRequest(message: Message<CreateScenarioRequest>) {
        val request = message.body()
        logInfo("Received request to create scenario: $request")

        val response = scenarioClient.createScenario(asServiceCreateRequest(request))

        message.reply(
            createScenarioResponse {
                this.status = response.status
                this.id = response.id
            }
        )
    }
}
