package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.scenario.api.ScenarioRunEventKt
import metisloop.services.scenario.api.ScenarioRunEventKt.StepExecutedKt.assets
import metisloop.services.scenario.api.StreamScenarioRunRequest
import metisloop.services.scenario.api.scenarioRunEvent
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.db.tables.records.ScenarioRunsRecord
import metisloop.shared.lib.UnsubscribeStream
import metisloop.shared.lib.ext.unpack
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.patterns.CancellableObserver
import metisloop.shared.lib.patterns.STREAM_REPLY_ADDRESS
import metisloop.shared.lib.patterns.observeSafely
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent.EventCase

@Suppress("unused")
class StreamScenario(private val context: ScenarioContext) : BaseVerticle() {

    private val scenarioRunDao = context.daoFactory.createScenarioRunsDao()

    private val observers = mutableMapOf<String, CancellableObserver<Any, FlowRunEvent>>()

    private val flowService = context.flowServiceClient.service()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(ScenarioConst.VerticleAddress.STREAM_SCENARIO_RUN_ADDRESS)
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
                ?: throw NotFoundException("Scenario run not found")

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

        observers[streamAddress] = observer
    }

    @MessageHandler
    fun onUnsubscribeStream(message: Message<UnsubscribeStream>) {
        val request = message.body()
        val streamAddress = request.streamAddress
        logInfo("Received unsubscribe for stream address :$streamAddress")
        val observer =
            observers.remove(streamAddress)
                ?: return logWarn("No observers found for stream address $streamAddress")
        logInfo("Cancelling observer for stream address : $streamAddress")
        observer.cancel()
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

    fun asScenarioEvent(
        scenarioRun: ScenarioRunsRecord,
        event: ScenarioRunnerEvent.RegressionScenarioStarted,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        scenarioRunStarted =
            ScenarioRunEventKt.scenarioRunStarted {
                runId = scenarioRun.scenarioRunId!!
                scenarioId = scenarioRun.scenarioId!!
                startedAt = metadata.createdAt
                initialUrl = event.initialUrl
            }
    }

    fun asScenarioEvent(
        scenarioRun: ScenarioRunsRecord,
        event: ScenarioRunnerEvent.ExploratoryScenarioStarted,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        scenarioRunStarted =
            ScenarioRunEventKt.scenarioRunStarted {
                runId = scenarioRun.scenarioRunId!!
                scenarioId = scenarioRun.scenarioId!!
                startedAt = metadata.createdAt
                initialUrl = event.initialUrl
            }
    }

    fun asScenarioEvent(
        event: ScenarioRunnerEvent.ObjectiveStarted,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        objectiveStarted =
            ScenarioRunEventKt.objectiveStarted {
                objectiveId = event.objectiveId
                goal = event.objectiveGoal
                assertion = event.objectiveAssertion
                startedAt = metadata.createdAt
            }
    }

    fun asScenarioEvent(
        event: ScenarioRunnerEvent.ObjectiveCompleted,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        objectiveCompleted =
            ScenarioRunEventKt.objectiveCompleted {
                objectiveId = event.objectiveId
                successful = true
                completedAt = metadata.createdAt
            }
    }

    fun asScenarioEvent(event: ScenarioRunnerEvent.StepPrepared, metadata: FlowRunEvent.Metadata) =
        scenarioRunEvent {
            stepGenerated =
                ScenarioRunEventKt.stepGenerated {
                    stepId = event.stepId
                    objectiveId = event.objectiveId
                    stepNumber = event.stepNumber
                    description = event.generatedStep.name
                    generatedAt = metadata.createdAt
                }
        }

    fun asScenarioEvent(event: ScenarioRunnerEvent.StepStarted, metadata: FlowRunEvent.Metadata) =
        scenarioRunEvent {
            stepStarted =
                ScenarioRunEventKt.stepStarted {
                    stepId = event.stepId
                    objectiveId = event.objectiveId
                    stepNumber = event.stepNumber
                    startedAt = metadata.createdAt
                }
        }

    fun asScenarioEvent(event: ScenarioRunnerEvent.StepCompleted, metadata: FlowRunEvent.Metadata) =
        scenarioRunEvent {
            stepExecuted =
                ScenarioRunEventKt.stepExecuted {
                    stepId = event.stepId
                    objectiveId = event.objectiveId
                    stepNumber = event.stepNumber
                    description = event.stepName
                    successful = event.passed
                    executedAt = metadata.createdAt
                    if (event.hasAssets()) {
                        val eventAssets = event.assets
                        assets = assets {
                            recordingUrl =
                                context.gcsUrlSigner?.signUrl(eventAssets.gifUrl)
                                    ?: eventAssets.gifUrl
                            screenshotUrls.addAll(
                                context.gcsUrlSigner?.signUrls(eventAssets.screenshotUrlsList)
                                    ?: eventAssets.screenshotUrlsList
                            )
                            htmlSnapshotUrl = "TODO"
                        }
                    }
                }
        }

    fun asScenarioEvent(
        scenarioRun: ScenarioRunsRecord,
        event: ScenarioRunnerEvent.ScenarioCompleted,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        scenarioRunCompleted =
            ScenarioRunEventKt.scenarioRunCompleted {
                runId = scenarioRun.scenarioRunId!!
                successful = true
                completedAt = metadata.createdAt
            }
    }

    fun asScenarioEvent(
        scenarioRun: ScenarioRunsRecord,
        event: ScenarioRunnerEvent.ScenarioError,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        scenarioRunCompleted =
            ScenarioRunEventKt.scenarioRunCompleted {
                runId = scenarioRun.scenarioRunId!!
                successful = false
                errorMessage = event.errorMessage
                completedAt = metadata.createdAt
            }
    }
}
