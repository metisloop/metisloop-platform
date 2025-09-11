package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.scenario.ScenarioConst
import metisloop.services.scenario.api.ListScenarioRunsRequest
import metisloop.services.scenario.api.ScenarioRun
import metisloop.services.scenario.api.listScenarioRunsResponse
import metisloop.services.scenario.app.ScenarioContext
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.successStatus

@Suppress("unused")
class ListScenarioRunsVerticle(context: ScenarioContext) : BaseVerticle() {

    override fun resolveAddress(config: JsonObject): String {
        return ScenarioConst.VerticleAddress.LIST_SCENARIO_RUNS_ADDRESS
    }

    @MessageHandler
    suspend fun onListScenarioRunsRequest(message: Message<ListScenarioRunsRequest>) {
        val request = message.body()
        logInfo("Received request to list scenario runs: $request")

        val filter = if (request.hasFilter()) request.filter else null
        // TODO: Implement scenario runs functionality
        val runs = emptyList<ScenarioRun>()

        message.reply(
            listScenarioRunsResponse {
                this.status = successStatus()
                this.scenarioRuns.addAll(runs)
            }
        )
    }
}
