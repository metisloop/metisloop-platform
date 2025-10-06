package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.scenario.ScenarioRunEventKt.objectiveCompleted
import metisloop.gateways.metis.api.scenario.ScenarioRunEventKt.objectiveStarted
import metisloop.gateways.metis.api.scenario.ScenarioRunEventKt.objectiveStepCompleted
import metisloop.gateways.metis.api.scenario.ScenarioRunEventKt.objectiveStepStarted
import metisloop.gateways.metis.api.scenario.ScenarioRunEventKt.objectiveStepThought
import metisloop.gateways.metis.api.scenario.ScenarioRunEventKt.objectiveThought
import metisloop.gateways.metis.api.scenario.ScenarioRunEventKt.scenarioRunCompleted
import metisloop.gateways.metis.api.scenario.ScenarioRunEventKt.scenarioRunStarted
import metisloop.gateways.metis.api.scenario.ScenarioRunEventKt.scenarioThought
import metisloop.gateways.metis.api.scenario.StreamScenarioRunRequest
import metisloop.gateways.metis.api.scenario.scenarioRunEvent
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.scenario.api.ScenarioRunEvent
import metisloop.services.scenario.api.streamScenarioRunRequest
import metisloop.shared.lib.SharedConst.BusHeader
import metisloop.shared.lib.UnsubscribeStream
import metisloop.shared.lib.patterns.CancellableObserver
import metisloop.shared.lib.patterns.observe
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class StreamScenarioRunGateway(context: MetisContext) : BaseVerticle() {

    private val scenarioClient = context.scenarioServiceClient
    private val observers = mutableMapOf<String, CancellableObserver<Any, ScenarioRunEvent>>()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.ScenarioAddress.STREAM_SCENARIO_RUN_ADDRESS)
    }

    @MessageHandler
    fun onStreamScenarioRunRequest(message: Message<StreamScenarioRunRequest>) {
        val request = message.body()
        val streamAddress = message.headers()[BusHeader.STREAM_REPLY_ADDRESS]

        logInfo(
            "Received request to stream scenario run: $request with reply address $streamAddress"
        )

        val serviceRequest = streamScenarioRunRequest { runId = request.runId }

        val observer =
            observe<ScenarioRunEvent>(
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
                                ScenarioRunEvent.EventCase.OBJECTIVE_STEP_STARTED -> {
                                    asGatewayEvent(serviceEvent.objectiveStepStarted)
                                }
                                ScenarioRunEvent.EventCase.OBJECTIVE_STEP_COMPLETED -> {
                                    asGatewayEvent(serviceEvent.objectiveStepCompleted)
                                }
                                ScenarioRunEvent.EventCase.SCENARIO_RUN_COMPLETED -> {
                                    asGatewayEvent(serviceEvent.scenarioRunCompleted)
                                }
                                ScenarioRunEvent.EventCase.SCENARIO_THOUGHT -> {
                                    asGatewayEvent(serviceEvent.scenarioThought)
                                }
                                ScenarioRunEvent.EventCase.OBJECTIVE_THOUGHT -> {
                                    asGatewayEvent(serviceEvent.objectiveThought)
                                }
                                ScenarioRunEvent.EventCase.OBJECTIVE_STEP_THOUGHT -> {
                                    asGatewayEvent(serviceEvent.objectiveStepThought)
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

        scenarioClient.streamScenarioRun(message.headers(), serviceRequest, observer)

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

    fun asGatewayEvent(event: ScenarioRunEvent.ScenarioRunStarted) = scenarioRunEvent {
        this.scenarioRunStarted = scenarioRunStarted {
            runId = event.runId
            scenarioId = event.scenarioId
            initialUrl = event.initialUrl
            startedAt = event.startedAt
        }
    }

    fun asGatewayEvent(event: ScenarioRunEvent.ObjectiveStarted) = scenarioRunEvent {
        this.objectiveStarted = objectiveStarted {
            objectiveId = event.objectiveId
            goal = event.goal
            if (event.hasAssertion()) {
                assertion = event.assertion
            }
            startedAt = event.startedAt
        }
    }

    fun asGatewayEvent(event: ScenarioRunEvent.ObjectiveCompleted) = scenarioRunEvent {
        this.objectiveCompleted = objectiveCompleted {
            objectiveId = event.objectiveId
            successful = event.successful
            if (event.hasDetails()) {
                details = event.details
            }
            completedAt = event.completedAt
        }
    }

    fun asGatewayEvent(event: ScenarioRunEvent.ObjectiveStepStarted) = scenarioRunEvent {
        this.objectiveStepStarted = objectiveStepStarted {
            objectiveId = event.objectiveId
            stepNumber = event.stepNumber
            startedAt = event.startedAt
        }
    }

    fun asGatewayEvent(event: ScenarioRunEvent.ObjectiveStepCompleted) = scenarioRunEvent {
        this.objectiveStepCompleted = objectiveStepCompleted {
            objectiveId = event.objectiveId
            stepNumber = event.stepNumber
            successful = event.successful
            if (event.hasDetails()) {
                details = event.details
            }
            if (event.hasUrlVisited()) {
                urlVisited = event.urlVisited
            }
            if (event.hasScreenshotUrl()) {
                screenshotUrl = event.screenshotUrl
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
            completedAt = event.completedAt
        }
    }

    fun asGatewayEvent(event: ScenarioRunEvent.ScenarioRunCompleted) = scenarioRunEvent {
        this.scenarioRunCompleted = scenarioRunCompleted {
            runId = event.runId
            successful = event.successful
            if (event.hasDetails()) {
                details = event.details
            }
            completedAt = event.completedAt
        }
    }

    fun asGatewayEvent(event: ScenarioRunEvent.ScenarioThought) = scenarioRunEvent {
        this.scenarioThought = scenarioThought { thought = event.thought }
    }

    fun asGatewayEvent(event: ScenarioRunEvent.ObjectiveThought) = scenarioRunEvent {
        this.objectiveThought = objectiveThought {
            objectiveId = event.objectiveId
            thought = event.thought
        }
    }

    fun asGatewayEvent(event: ScenarioRunEvent.ObjectiveStepThought) = scenarioRunEvent {
        this.objectiveStepThought = objectiveStepThought {
            objectiveId = event.objectiveId
            stepNumber = event.stepNumber
            thought = event.thought
        }
    }
}
