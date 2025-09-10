package metisloop.gateways.metis.app.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlin.collections.iterator
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import metisloop.gateways.metis.MetisConst
import metisloop.gateways.metis.api.ListScenarioRunsRequest
import metisloop.gateways.metis.api.ListScenariosRequest
import metisloop.gateways.metis.api.StreamScenarioRunRequest
import metisloop.gateways.metis.api.listScenarioRunsResponse
import metisloop.gateways.metis.api.listScenariosResponse
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.scenario.api.listScenarioRunsRequest
import metisloop.services.scenario.api.listScenariosRequest
import metisloop.shared.lib.patterns.STREAM_REPLY_ADDRESS
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ScenarioReadGateway(context: MetisContext) : BaseVerticle() {

    private val scenarioClient = context.scenarioServiceClient

    override fun resolveAddress(config: JsonObject): String {
        return MetisConst.VerticleAddress.READ_SCENARIO_ADDRESS
    }

    @MessageHandler
    suspend fun onListScenariosRequest(message: Message<ListScenariosRequest>) {
        val request = message.body()
        logInfo("Received request to list scenarios: $request")

        val response = scenarioClient.listScenarios(listScenariosRequest {})

        message.reply(
            listScenariosResponse {
                this.status = response.status
                this.scenarios.addAll(response.scenariosList.map { asGatewayScenario(it) })
            }
        )
    }

    @MessageHandler
    suspend fun onListScenarioRunsRequest(message: Message<ListScenarioRunsRequest>) {
        val request = message.body()
        logInfo("Received request to list scenario runs: $request")

        val serviceRequest = listScenarioRunsRequest {
            if (request.hasFilter()) {
                this.filter = asServiceFilter(request.filter)
            }
        }

        val response = scenarioClient.listScenarioRuns(serviceRequest)

        message.reply(
            listScenarioRunsResponse {
                this.status = response.status
                this.scenarioRuns.addAll(response.scenarioRunsList.map { asGatewayScenarioRun(it) })
            }
        )
    }

    @MessageHandler
    suspend fun onStreamScenarioRunRequest(message: Message<StreamScenarioRunRequest>) {
        val request = message.body()
        val streamAddress = message.headers()[STREAM_REPLY_ADDRESS]

        logInfo(
            "Received request to stream scenario run: $request with reply address $streamAddress"
        )

        val serviceRequest = asServiceStreamRequest(request)

        withTimeout(5.minutes) {
            withContext(Dispatchers.IO) {
                val eventIterator = scenarioClient.streamScenarioRun(serviceRequest)

                for (serviceEvent in eventIterator) {
                    logInfo("***** SCENARIO EVENT RECEVIED: $serviceEvent")
                    val gatewayEvent = asGatewayScenarioRunEvents(serviceEvent)
                    logInfo("***** GATEWAY EVENT SENT: $serviceEvent")
                    send(streamAddress, gatewayEvent)
                }
            }
        }
    }
}
