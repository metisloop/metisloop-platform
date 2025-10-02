package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.time.OffsetDateTime
import metisloop.services.flow.api.SubmitFlowRunInputRequest
import metisloop.services.flow.api.submitFlowRunInputResponse
import metisloop.services.flow.app.FlowConst.VerticleAddress
import metisloop.services.flow.app.FlowContext
import metisloop.services.flow.app.api.ControllerDeployer
import metisloop.services.flow.app.api.ControllerDeploymentParams
import metisloop.services.flow.app.api.asControllerEvent
import metisloop.services.flow.db.tables.records.FlowRunEventsRecord
import metisloop.services.flow.db.tables.records.FlowRunsRecord
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.controller.ReplayControllerEventsResponse
import metisloop.workflow.controller.createControllerAddress
import metisloop.workflow.controller.replayControllerEventsRequest
import metisloop.workflow.controller.submitInputControllerRequest

@Suppress("unused")
class SubmitFlowRunInput(context: FlowContext) : BaseVerticle() {

    private val flowRunDao = context.daoFactory.createFlowRunsDao()
    private val flowDao = context.daoFactory.createFlowDao()
    private val flowRunEventsDao = context.daoFactory.createFlowRunEventsDao()
    private val flowRegistry = context.flowRegistry

    private lateinit var controllerDeployer: ControllerDeployer

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(VerticleAddress.SUBMIT_FLOW_RUN_INPUT_ADDRESS)
    }

    override suspend fun onStarted(config: JsonObject) {
        super.onStarted(config)
        controllerDeployer = ControllerDeployer(vertx, flowRegistry)
    }

    @MessageHandler
    suspend fun onSubmitFlowRunInput(message: Message<SubmitFlowRunInputRequest>) {
        val body = message.body()
        val runId = body.runId
        logInfo("Submitting Response Input Request for run $runId")

        // Check if flow run exists in database
        val flowRunRecord =
            flowRunDao.findByFlowRunId(runId) ?: throw NotFoundException("Flow run not found")

        val suspendOnInput = flowRunRecord.suspendOnInput ?: false

        if (suspendOnInput) {
            // Controller is suspended - need to wake it up
            logInfo("Flow run $runId has suspendOnInput enabled - recreating controller")
            recreateAndReplayController(runId, body, message)
        } else {
            // Controller is running - submit input directly
            sendInputToController(runId, body, message)
        }
    }

    private suspend fun sendInputToController(
        runId: String,
        body: SubmitFlowRunInputRequest,
        message: Message<SubmitFlowRunInputRequest>,
    ) {
        val controllerAddress = createControllerAddress(runId)
        send(
            controllerAddress,
            submitInputControllerRequest {
                this.inputId = body.inputId
                this.input = body.input
            },
        )
        // Update the flow run's updated_at timestamp
        flowRunDao.updateByFlowRunId(runId, OffsetDateTime.now())
        message.reply(submitFlowRunInputResponse { this.status = successStatus() })
    }

    private suspend fun recreateAndReplayController(
        runId: String,
        body: SubmitFlowRunInputRequest,
        message: Message<SubmitFlowRunInputRequest>,
    ) {
        val flowRunRecord = flowRunDao.findByFlowRunId(runId)!!
        val flowId = flowRunRecord.flowId!!
        val flow = flowDao.findByFlowId(flowId) ?: throw NotFoundException("Flow not found")

        val suspendOnInput = flowRunRecord.suspendOnInput ?: false
        if (suspendOnInput) {
            logInfo("Recreating suspended controller for run $runId (flow: $flowId)")
            val deploymentResult =
                controllerDeployer.deploy(
                    ControllerDeploymentParams(
                        flowId = flowId,
                        runId = runId,
                        flowName = flow.flowName!!,
                        eventAddress = VerticleAddress.FLOW_EVENTS_ADDRESS,
                        suspendOnInput = suspendOnInput,
                        enableStateRecovery = suspendOnInput,
                    )
                )

            val controllerAddress = deploymentResult.controllerAddress
            val deploymentId = deploymentResult.deploymentId

            logInfo("Controller deployed at $controllerAddress with deployment ID: $deploymentId")

            // Step 5: Load all events from database
            val controllerEvents = loadControllerEvents(runId, flowRunRecord)

            val batches = batchEvents(controllerEvents)
            logInfo("Split ${controllerEvents.size} events into ${batches.size} batch(es)")

            // Step 7: Send batches and wait for responses
            for ((index, batch) in batches.withIndex()) {
                val isFinalBatch = (index == batches.size - 1)

                logInfo(
                    "Sending batch ${index + 1}/${batches.size} with ${batch.size} events (final=$isFinalBatch)"
                )

                val response =
                    request<ReplayControllerEventsResponse>(
                        controllerAddress,
                        replayControllerEventsRequest {
                            this.controllerEvents.addAll(batch)
                            this.isFinalEvent = isFinalBatch
                        },
                    )

                if (!response.success) {
                    throw IllegalStateException(
                        "Error replaying events: ${response.errorMessage ?: "unknown error"}"
                    )
                }

                logInfo("Batch ${index + 1}/${batches.size} replayed successfully")
            }

            logInfo("All events replayed successfully, controller is now ready")

            // Step 8: Send the input to the controller
            sendInputToController(runId, body, message)
        }
    }

    private fun loadControllerEvents(
        runId: String,
        flowRunRecord: FlowRunsRecord,
    ): List<ControllerEvent> {
        val maxAttempts = 5
        var eventRecords: List<FlowRunEventsRecord> = emptyList()
        var lastEvent: FlowRunEventsRecord? = null
        var controllerEvent: ControllerEvent? = null
        var isSuspended = false

        repeat(maxAttempts) { attempt ->
            eventRecords = flowRunEventsDao.findByRunId(runId)
            lastEvent =
                eventRecords.lastOrNull()
                    ?: throw IllegalStateException(
                        "No events found for flow run $runId (attempt $attempt)"
                    )

            controllerEvent = asControllerEvent(lastEvent, flowRunRecord)
            isSuspended =
                controllerEvent!!.hasLifecycleEvent() &&
                    controllerEvent!!.lifecycleEvent.hasFlowSuspended()

            if (isSuspended) {
                logInfo("Suspended event found after $attempt attempt(s)")
                return eventRecords.map { eventRecord ->
                    asControllerEvent(eventRecord, flowRunRecord)
                }
            }

            logInfo(
                "Suspended event not found yet, retrying... (attempt ${attempt + 1}/$maxAttempts)"
            )
            if (attempt < maxAttempts - 1) {
                Thread.sleep(250) // delay 100ms before retry
            }
        }

        throw IllegalStateException(
            "Flow run $runId did not reach suspended state after $maxAttempts attempts"
        )
    }

    private fun batchEvents(events: List<ControllerEvent>): List<List<ControllerEvent>> {
        val maxBatchSize = 1_000_000 // 1MB
        val batches = mutableListOf<List<ControllerEvent>>()
        var currentBatch = mutableListOf<ControllerEvent>()
        var currentBatchSize = 0

        for (event in events) {
            val eventSize = event.serializedSize

            // If adding this event would exceed the limit, start a new batch
            if (currentBatchSize + eventSize > maxBatchSize && currentBatch.isNotEmpty()) {
                batches.add(currentBatch)
                currentBatch = mutableListOf()
                currentBatchSize = 0
            }

            currentBatch.add(event)
            currentBatchSize += eventSize
        }

        // Add the last batch if not empty
        if (currentBatch.isNotEmpty()) {
            batches.add(currentBatch)
        }

        return batches
    }
}
