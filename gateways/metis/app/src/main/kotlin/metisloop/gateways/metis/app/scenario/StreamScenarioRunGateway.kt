package metisloop.gateways.metis.app.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.MetisConst
import metisloop.gateways.metis.api.StreamScenarioRunRequest
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.scenario.api.ScenarioRunEvents
import metisloop.shared.lib.patterns.STREAM_REPLY_ADDRESS
import metisloop.shared.lib.patterns.observeSafely
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class StreamScenarioRunGateway(context: MetisContext) : BaseVerticle() {

    private val scenarioClient = context.scenarioServiceClient

    override fun resolveAddress(config: JsonObject): String {
        return MetisConst.ScenarioAddress.STREAM_SCENARIO_RUN_ADDRESS
    }

    @MessageHandler
    fun onStreamScenarioRunRequest(message: Message<StreamScenarioRunRequest>) {
        val request = message.body()
        val streamAddress = message.headers()[STREAM_REPLY_ADDRESS]

        logInfo(
            "Received request to stream scenario run: $request with reply address $streamAddress"
        )

        val serviceRequest = asServiceStreamRequest(request)

        val observer =
            observeSafely<ScenarioRunEvents>(
                onNext = onNext@{ serviceEvent ->
                        val gatewayEvent =
                            when (serviceEvent.eventCase) {
                                ScenarioRunEvents.EventCase.SCENARIO_RUN_STARTED -> {
                                    asGatewayEvent(serviceEvent.scenarioRunStarted)
                                }
                                ScenarioRunEvents.EventCase.OBJECTIVE_STARTED -> {
                                    asGatewayEvent(serviceEvent.objectiveStarted)
                                }
                                ScenarioRunEvents.EventCase.OBJECTIVE_COMPLETED -> {
                                    asGatewayEvent(serviceEvent.objectiveCompleted)
                                }
                                ScenarioRunEvents.EventCase.STEP_GENERATED -> {
                                    asGatewayEvent(serviceEvent.stepGenerated)
                                }
                                ScenarioRunEvents.EventCase.STEP_EXECUTED -> {
                                    asGatewayEvent(serviceEvent.stepExecuted)
                                }
                                ScenarioRunEvents.EventCase.SCENARIO_RUN_COMPLETED -> {
                                    asGatewayEvent(serviceEvent.scenarioRunCompleted)
                                }
                                ScenarioRunEvents.EventCase.EVENT_NOT_SET -> {
                                    logWarn("Received empty event, skipping")
                                    return@onNext
                                }
                            }
                        send(streamAddress, gatewayEvent)
                    },
                onError = { error ->
                    logError("Stream error in scenario run: ${error.message}", error as? Exception)
                },
                onComplete = { logInfo("Scenario run stream completed") },
            )

        scenarioClient.streamScenarioRun(serviceRequest, observer)
    }
}
