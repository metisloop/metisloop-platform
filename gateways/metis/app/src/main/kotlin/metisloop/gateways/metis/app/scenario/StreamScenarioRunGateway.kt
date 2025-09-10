package metisloop.gateways.metis.app.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlin.collections.iterator
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import metisloop.gateways.metis.MetisConst
import metisloop.gateways.metis.api.StreamScenarioRunRequest
import metisloop.gateways.metis.app.MetisContext
import metisloop.shared.lib.patterns.STREAM_REPLY_ADDRESS
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class StreamScenarioRunGateway(context: MetisContext) : BaseVerticle() {

    private val scenarioClient = context.scenarioServiceClient

    override fun resolveAddress(config: JsonObject): String {
        return MetisConst.ScenarioAddress.STREAM_SCENARIO_RUN_ADDRESS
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
                    val gatewayEvent = asGatewayScenarioRunEvents(serviceEvent)
                    send(streamAddress, gatewayEvent)
                }
            }
        }
    }
}
