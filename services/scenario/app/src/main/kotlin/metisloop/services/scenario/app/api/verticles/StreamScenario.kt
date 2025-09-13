package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.scenario.api.StreamScenarioRunRequest
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.app.api.ScenarioMapper.asScenarioEvent
import metisloop.services.scenario.db.tables.records.ScenarioRunsRecord
import metisloop.shared.lib.ErrorResponses
import metisloop.shared.lib.ext.fail
import metisloop.shared.lib.patterns.STREAM_REPLY_ADDRESS
import metisloop.shared.lib.patterns.observeSafely
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.unpack
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent.EventCase

@Suppress("unused")
class StreamScenario(context: ScenarioContext) : BaseVerticle() {

    private val scenarioRunDao = context.daoFactory.createScenarioRunsDao()

    private val flowService = context.flowServiceClient.service()

    override fun resolveAddress(config: JsonObject): String {
        return ScenarioConst.VerticleAddress.STREAM_SCENARIO_RUN_ADDRESS
    }

    @MessageHandler
    fun onStreamScenarioRunRequest(message: Message<StreamScenarioRunRequest>) {
        val request = message.body()

        val streamAddress = message.headers()[STREAM_REPLY_ADDRESS]

        logInfo(
            "Received request to stream scenario run: $request with reply address $streamAddress"
        )

        val scenarioRun =
            scenarioRunDao.findByScenarioRunId(request.runId)
                ?: return message.fail(ErrorResponses.NOT_FOUND_ERROR_RESPONSE)

        val observer =
            observeSafely<FlowRunEvent>(
                onNext = { flowRunEvent ->
                    if (flowRunEvent.hasFlowEvent()) {
                        val flowEvent = flowRunEvent.flowEvent.unpack(ScenarioRunnerEvent.parser())
                        handleFlowEvent(
                            streamAddress,
                            scenarioRun,
                            flowRunEvent.metadata,
                            flowEvent,
                        )
                    }
                },
                onError = { error ->
                    logError("Stream error in scenario flow: ${error.message}", error as? Exception)
                },
                onComplete = { logInfo("Scenario flow stream completed") },
            )

        flowService.streamFlow(scenarioRun.flowRunId!!, observer)
    }

    private fun handleFlowEvent(
        streamAddress: String,
        scenarioRun: ScenarioRunsRecord,
        metadata: FlowRunEvent.Metadata,
        flowEvent: ScenarioRunnerEvent,
    ) {
        val event =
            when (flowEvent.eventCase) {
                EventCase.REGRESSION_SCENARIO_STARTED -> {
                    asScenarioEvent(scenarioRun, flowEvent.regressionScenarioStarted, metadata)
                }

                EventCase.EXPLORATORY_SCENARIO_STARTED -> {
                    asScenarioEvent(scenarioRun, flowEvent.exploratoryScenarioStarted, metadata)
                }

                EventCase.OBJECTIVE_STARTED -> {
                    asScenarioEvent(flowEvent.objectiveStarted, metadata)
                }

                EventCase.OBJECTIVE_COMPLETED -> {
                    asScenarioEvent(flowEvent.objectiveCompleted, metadata)
                }

                EventCase.STEP_PREPARED -> {
                    asScenarioEvent(flowEvent.stepPrepared, metadata)
                }

                EventCase.STEP_STARTED -> {
                    asScenarioEvent(flowEvent.stepStarted, metadata)
                }

                EventCase.STEP_COMPLETED -> {
                    asScenarioEvent(flowEvent.stepCompleted, metadata)
                }

                EventCase.SCENARIO_COMPLETED -> {
                    asScenarioEvent(scenarioRun, flowEvent.scenarioCompleted, metadata)
                }

                EventCase.SCENARIO_ERROR -> {
                    asScenarioEvent(scenarioRun, flowEvent.scenarioError, metadata)
                }

                else -> {
                    logInfo("Unexpected event received : $flowEvent")
                    null
                }
            }
        event?.let { send(streamAddress, it) }
    }
}
