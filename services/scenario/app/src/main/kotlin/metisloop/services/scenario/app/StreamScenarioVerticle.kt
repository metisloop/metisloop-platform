package metisloop.services.scenario.app

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.time.OffsetDateTime
import metisloop.services.flow.api.client.FlowServiceClient
import metisloop.services.flow.api.observer.FlowEventsObserver
import metisloop.services.scenario.ScenarioConst
import metisloop.services.scenario.api.ScenarioRunEventsKt.StepExecutedKt.assets
import metisloop.services.scenario.api.ScenarioRunEventsKt.objectiveCompleted
import metisloop.services.scenario.api.ScenarioRunEventsKt.objectiveStarted
import metisloop.services.scenario.api.ScenarioRunEventsKt.scenarioRunCompleted
import metisloop.services.scenario.api.ScenarioRunEventsKt.scenarioRunStarted
import metisloop.services.scenario.api.ScenarioRunEventsKt.stepExecuted
import metisloop.services.scenario.api.ScenarioRunEventsKt.stepGenerated
import metisloop.services.scenario.api.StreamScenarioRunRequest
import metisloop.services.scenario.api.scenarioRunEvents
import metisloop.services.scenario.db.ScenarioDaoFactory
import metisloop.services.scenario.db.tables.records.ScenarioRunsRecord
import metisloop.shared.lib.ErrorResponses
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.ext.fail
import metisloop.shared.lib.patterns.STREAM_REPLY_ADDRESS
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent

@Suppress("unused")
class StreamScenarioVerticle(daoFactory: ScenarioDaoFactory, flowServiceClient: FlowServiceClient) :
    BaseVerticle() {

    private val scenarioRunDao = daoFactory.createScenarioRunsDao()

    private val flowService = flowServiceClient.service()

    override fun resolveAddress(config: JsonObject): String {
        return ScenarioConst.VerticleAddress.STREAM_SCENARIO_RUN_ADDRESS
    }

    @MessageHandler
    suspend fun onStreamScenarioRunRequest(message: Message<StreamScenarioRunRequest>) {
        val request = message.body()

        val streamAddress = message.headers()[STREAM_REPLY_ADDRESS]

        logInfo(
            "Received request to stream scenario run: $request with reply address $streamAddress"
        )

        val scenarioRun =
            scenarioRunDao.findByScenarioRunId(request.runId)
                ?: return message.fail(ErrorResponses.NOT_FOUND_ERROR_RESPONSE)

        FlowEventsObserver(ScenarioRunnerEvent.parser()).use { observer ->
            flowService.streamFlow(
                scenarioRun.flowRunId!!,
                observer.observe(handleFlowEvent(streamAddress, scenarioRun)),
            )

            logInfo("AWAITING NOW") // AWAITING NOW
            observer.awaitEvent { it.hasScenarioCompleted() }
            logInfo("RETURNING NOW")
        }
    }

    private fun handleFlowEvent(
        streamAddress: String,
        scenarioRun: ScenarioRunsRecord,
    ): (ScenarioRunnerEvent) -> Unit = { flowEvent: ScenarioRunnerEvent ->
        when (flowEvent.eventCase) {
            ScenarioRunnerEvent.EventCase.REGRESSION_SCENARIO_STARTED -> {
                send(
                    streamAddress,
                    scenarioRunEvents {
                        this.scenarioRunStarted = scenarioRunStarted {
                            this.runId = scenarioRun.scenarioRunId!!
                            this.scenarioId = scenarioRun.scenarioId!!
                            this.startedAt = OffsetDateTime.now().asProtoTimestamp()
                            this.initialUrl = "TODO"
                        }
                    },
                )
            }

            ScenarioRunnerEvent.EventCase.EXPLORATORY_SCENARIO_STARTED -> {
                send(
                    streamAddress,
                    scenarioRunEvents {
                        this.scenarioRunStarted = scenarioRunStarted {
                            this.runId = scenarioRun.scenarioRunId!!
                            this.scenarioId = scenarioRun.scenarioId!!
                            this.startedAt = OffsetDateTime.now().asProtoTimestamp()
                            this.initialUrl = "TODO"
                        }
                    },
                )
            }

            ScenarioRunnerEvent.EventCase.OBJECTIVE_STARTED -> {
                val scenarioEvent = flowEvent.objectiveStarted
                send(
                    streamAddress,
                    scenarioRunEvents {
                        this.objectiveStarted = objectiveStarted {
                            this.objectiveId = scenarioEvent.objectiveId
                            this.goal = scenarioEvent.objectiveDescription
                            this.assertion = "BLAH"
                            this.startedAt = OffsetDateTime.now().asProtoTimestamp()
                        }
                    },
                )
            }

            ScenarioRunnerEvent.EventCase.OBJECTIVE_COMPLETED -> {
                val scenarioEvent = flowEvent.objectiveStarted
                send(
                    streamAddress,
                    scenarioRunEvents {
                        this.objectiveCompleted = objectiveCompleted {
                            this.objectiveId = scenarioEvent.objectiveId
                            this.successful = true
                            this.completedAt = OffsetDateTime.now().asProtoTimestamp()
                        }
                    },
                )
            }

            ScenarioRunnerEvent.EventCase.STEP_PREPARED -> {
                val scenarioEvent = flowEvent.stepPrepared
                send(
                    streamAddress,
                    scenarioRunEvents {
                        this.stepGenerated = stepGenerated {
                            this.objectiveId = scenarioEvent.objectiveId
                            this.stepNumber = 123
                            this.description = scenarioEvent.generatedStep.name
                            this.generatedAt = OffsetDateTime.now().asProtoTimestamp()
                        }
                    },
                )
            }

            ScenarioRunnerEvent.EventCase.STEP_COMPLETED -> {
                val scenarioEvent = flowEvent.stepCompleted
                send(
                    streamAddress,
                    scenarioRunEvents {
                        this.stepExecuted = stepExecuted {
                            this.objectiveId = scenarioEvent.objectiveId
                            this.stepNumber = 123
                            this.description = scenarioEvent.stepName
                            this.successful = scenarioEvent.passed
                            this.executedAt = OffsetDateTime.now().asProtoTimestamp()
                            this.assets = assets {
                                this.recordingUrl = "TODO"
                                this.screenshotUrl.add("TODO")
                                this.htmlSnapshotUrl = "TODO"
                            }
                        }
                    },
                )
            }

            ScenarioRunnerEvent.EventCase.SCENARIO_COMPLETED -> {
                send(
                    streamAddress,
                    scenarioRunEvents {
                        this.scenarioRunCompleted = scenarioRunCompleted {
                            this.runId = scenarioRun.scenarioRunId!!
                            this.successful = true
                            this.completedAt = OffsetDateTime.now().asProtoTimestamp()
                        }
                    },
                )
            }

            ScenarioRunnerEvent.EventCase.SCENARIO_ERROR -> {
                val scenarioEvent = flowEvent.scenarioError
                send(
                    streamAddress,
                    scenarioRunEvents {
                        this.scenarioRunCompleted = scenarioRunCompleted {
                            this.runId = scenarioRun.scenarioRunId!!
                            this.successful = false
                            this.errorMessage = scenarioEvent.errorMessage
                            this.completedAt = OffsetDateTime.now().asProtoTimestamp()
                        }
                    },
                )
            }

            else -> {
                logInfo("Ignoring ${flowEvent.eventCase}")
            }
        }
    }
}
