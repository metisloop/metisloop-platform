package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.scenario.api.ScenarioRunEventKt
import metisloop.services.scenario.api.StreamScenarioRunRequest
import metisloop.services.scenario.api.scenarioRunEvent
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.db.tables.records.ScenarioRunsRecord
import metisloop.shared.lib.SharedConst.BusHeader
import metisloop.shared.lib.UnsubscribeStream
import metisloop.shared.lib.ext.unpack
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.patterns.CancellableObserver
import metisloop.shared.lib.patterns.observe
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

        val streamAddress = message.headers()[BusHeader.STREAM_REPLY_ADDRESS]

        logInfo(
            "Received request to stream scenario run: $request with reply address $streamAddress"
        )

        val scenarioRun =
            scenarioRunDao.findByScenarioRunId(request.runId)
                ?: throw NotFoundException("Scenario run not found")

        val observer =
            observe<FlowRunEvent>(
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
                EventCase.SCENARIO_STARTED -> {
                    asScenarioEvent(scenarioRun, flowEvent.scenarioStarted, metadata)
                }

                EventCase.OBJECTIVE_STARTED -> {
                    asScenarioEvent(flowEvent.objectiveStarted, metadata)
                }

                EventCase.OBJECTIVE_COMPLETED -> {
                    asScenarioEvent(flowEvent.objectiveCompleted, metadata)
                }

                EventCase.STEP_STARTED -> {
                    asScenarioEvent(flowEvent.stepStarted, metadata)
                }

                EventCase.STEP_COMPLETED -> {
                    asScenarioEvent(flowEvent.stepCompleted, metadata)
                }

                EventCase.SCENARIO_PASSED -> {
                    asScenarioEvent(scenarioRun, flowEvent.scenarioPassed, metadata)
                }

                EventCase.SCENARIO_FAILED -> {
                    asScenarioEvent(scenarioRun, flowEvent.scenarioFailed, metadata)
                }

                EventCase.SCENARIO_THOUGHT -> {
                    asScenarioEvent(flowEvent.scenarioThought, metadata)
                }

                EventCase.OBJECTIVE_THOUGHT -> {
                    asScenarioEvent(flowEvent.objectiveThought, metadata)
                }

                EventCase.OBJECTIVE_STEP_THOUGHT -> {
                    asScenarioEvent(flowEvent.objectiveStepThought, metadata)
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
        event: ScenarioRunnerEvent.ScenarioStarted,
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
                successful = event.overallPassed
                if (event.hasDetails()) {
                    details = event.details
                }
                completedAt = metadata.createdAt
            }
    }

    fun asScenarioEvent(
        event: ScenarioRunnerEvent.ObjectiveStepStarted,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        objectiveStepStarted =
            ScenarioRunEventKt.objectiveStepStarted {
                objectiveId = event.objectiveId
                stepNumber = event.stepNumber
                startedAt = metadata.createdAt
            }
    }

    fun asScenarioEvent(
        event: ScenarioRunnerEvent.ObjectiveStepCompleted,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        objectiveStepCompleted =
            ScenarioRunEventKt.objectiveStepCompleted {
                objectiveId = event.objectiveId
                stepNumber = event.stepNumber
                successful = event.successful
                if (event.hasUrlVisited()) {
                    urlVisited = event.urlVisited
                }
                if (event.hasScreenshotUrl()) {
                    screenshotUrl = context.gcsUrlSigner.maybeSignUrl(event.screenshotUrl)
                }
                if (event.hasThinking()) {
                    thinking = event.thinking
                }
                if (event.hasPreviousGoalEvaluation()) {
                    previousGoalEvaluation = event.previousGoalEvaluation
                }
                if (event.hasMemoryUpdate()) {
                    memoryUpdate = event.memoryUpdate
                }
                if (event.hasNextGoal()) {
                    nextGoal = event.nextGoal
                }
                completedAt = metadata.createdAt
            }
    }

    fun asScenarioEvent(
        scenarioRun: ScenarioRunsRecord,
        event: ScenarioRunnerEvent.ScenarioPassed,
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
        event: ScenarioRunnerEvent.ScenarioFailed,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        scenarioRunCompleted =
            ScenarioRunEventKt.scenarioRunCompleted {
                runId = scenarioRun.scenarioRunId!!
                successful = false
                details = event.errorMessage
                completedAt = metadata.createdAt
            }
    }

    fun asScenarioEvent(
        event: ScenarioRunnerEvent.ScenarioThought,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        scenarioThought = ScenarioRunEventKt.scenarioThought { thought = event.thought }
    }

    fun asScenarioEvent(
        event: ScenarioRunnerEvent.ObjectiveThought,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        objectiveThought =
            ScenarioRunEventKt.objectiveThought {
                objectiveId = event.objectiveId
                thought = event.thought
            }
    }

    fun asScenarioEvent(
        event: ScenarioRunnerEvent.ObjectiveStepThought,
        metadata: FlowRunEvent.Metadata,
    ) = scenarioRunEvent {
        objectiveStepThought =
            ScenarioRunEventKt.objectiveStepThought {
                objectiveId = event.objectiveId
                stepNumber = event.stepNumber
                thought = event.thought
            }
    }
}
