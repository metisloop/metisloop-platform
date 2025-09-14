package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.StreamScenarioRunRequest
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.scenario.api.ScenarioRunEvent
import metisloop.services.scenario.api.streamScenarioRunRequest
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

        val serviceRequest = streamScenarioRunRequest { runId = request.runId }

        val observer =
            observeSafely<ScenarioRunEvent>(
                onNext = onNext@{ serviceEvent ->
                        val gatewayEvent =
                            when (serviceEvent.eventCase) {
                                ScenarioRunEvent.EventCase.SCENARIO_RUN_STARTED -> {
                                    asGatewayEvent(serviceEvent.scenarioRunStarted)
                                }
                                ScenarioRunEvent.EventCase.OBJECTIVE_STARTED -> {
                                    asGatewayEvent(serviceEvent.objectiveStarted)
                                }
                                ScenarioRunEvent.EventCase.OBJECTIVE_COMPLETED -> {
                                    asGatewayEvent(serviceEvent.objectiveCompleted)
                                }
                                ScenarioRunEvent.EventCase.STEP_GENERATED -> {
                                    asGatewayEvent(serviceEvent.stepGenerated)
                                }
                                ScenarioRunEvent.EventCase.STEP_STARTED -> {
                                    asGatewayEvent(serviceEvent.stepStarted)
                                }
                                ScenarioRunEvent.EventCase.STEP_EXECUTED -> {
                                    asGatewayEvent(serviceEvent.stepExecuted)
                                }
                                ScenarioRunEvent.EventCase.SCENARIO_RUN_COMPLETED -> {
                                    asGatewayEvent(serviceEvent.scenarioRunCompleted)
                                }
                                ScenarioRunEvent.EventCase.EVENT_NOT_SET -> {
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
