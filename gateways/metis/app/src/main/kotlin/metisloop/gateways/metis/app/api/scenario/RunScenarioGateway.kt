package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.scenario.RunScenarioRequest
import metisloop.gateways.metis.api.scenario.runScenarioResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.scenario.api.runScenarioRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class RunScenarioGateway(context: MetisContext) : BaseVerticle() {

    private val scenarioClient = context.scenarioServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.ScenarioAddress.RUN_SCENARIO_ADDRESS)
    }

    @MessageHandler
    fun onRunScenarioRequest(message: Message<RunScenarioRequest>) {
        val request = message.body()
        logInfo("Received request to run scenario: $request")

        val response =
            scenarioClient.runScenario(
                message.headers(),
                runScenarioRequest {
                    this.scenarioId = request.scenarioId
                    this.personaId = request.personaId
                },
            )

        message.reply(
            runScenarioResponse {
                this.status = response.status
                this.id = response.id
            }
        )
    }
}
