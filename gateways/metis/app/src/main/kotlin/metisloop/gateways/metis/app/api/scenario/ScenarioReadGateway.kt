package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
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
import metisloop.gateways.metis.api.scenarioRunEvents
import metisloop.services.scenario.api.ScenarioServiceClient
import metisloop.services.scenario.api.listScenarioRunsRequest
import metisloop.services.scenario.api.listScenariosRequest
import metisloop.shared.lib.patterns.STREAM_REPLY_ADDRESS
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ScenarioReadGateway(private val scenarioClient: ScenarioServiceClient) : BaseVerticle() {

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

        try {
            val serviceRequest = asServiceStreamRequest(request)

            withTimeout(5.minutes) {
                withContext(Dispatchers.IO) {
                    val eventIterator = scenarioClient.streamScenarioRun(serviceRequest)

                    for (serviceEvent in eventIterator) {
                        val gatewayEvent = asGatewayScenarioRunEvents(serviceEvent)
                        send(streamAddress, gatewayEvent)
                    }
                }
            }
        } catch (e: Exception) {
            logError("Error streaming scenario run", e)
            send(
                streamAddress,
                scenarioRunEvents {
                    // Send empty event on error
                },
            )
        }
    }
}
