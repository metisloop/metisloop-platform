package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.time.OffsetDateTime
import metisloop.services.flow.api.SubmitFlowRunInputRequest
import metisloop.services.flow.api.submitFlowRunInputResponse
import metisloop.services.flow.app.FlowConst.VerticleAddress
import metisloop.services.flow.app.FlowContext
import metisloop.services.flow.app.api.asControllerEvent
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.ext.notFoundStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.lib.verticle.VerticleDeployer
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.ReplayControllerEventsResponse
import metisloop.workflow.controller.createControllerAddress
import metisloop.workflow.controller.ext.buildController
import metisloop.workflow.controller.replayControllerEventsRequest
import metisloop.workflow.controller.submitInputControllerRequest

@Suppress("unused")
class SubmitFlowRunInput(context: FlowContext) : BaseVerticle() {

    private val flowRunDao = context.daoFactory.createFlowRunsDao()
    private val flowDao = context.daoFactory.createFlowDao()
    private val flowRunEventsDao = context.daoFactory.createFlowRunEventsDao()
    private val flowRegistry = context.flowRegistry

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(VerticleAddress.SUBMIT_FLOW_RUN_INPUT_ADDRESS)
    }

    @MessageHandler
    suspend fun onSubmitFlowRunInput(message: Message<SubmitFlowRunInputRequest>) {
        val body = message.body()
        val runId = body.runId
        logInfo("Submitting Response Input Request for run $runId")

        // Check if flow run exists in database
        val flowRunRecord = flowRunDao.findByFlowRunId(runId)
        if (flowRunRecord == null) {
            logError("Flow run not found in database: $runId")
            throw NotFoundException("Flow run not found")
        }

        val enableHibernation = flowRunRecord.enableHibernation ?: false

        if (enableHibernation) {
            // Controller is hibernated - need to wake it up
            logInfo("Flow run $runId has hibernation enabled - recreating controller")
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
        try {
            val flowRunRecord = flowRunDao.findByFlowRunId(runId)!!
            val flowId = flowRunRecord.flowId!!
            val flowName = flowRunRecord.flowName!!

            logInfo("Looking up flow $flowId to recreate controller for run $runId")

            // Step 1: Retrieve flow details from database
            val flowRecord = flowDao.findByFlowId(flowId)
            if (flowRecord == null) {
                logError("Flow not found: $flowId")
                return message.reply(
                    submitFlowRunInputResponse { this.status = notFoundStatus("Flow not found") }
                )
            }

            // Step 2: Resolve workflow definition from registry
            val resolved = flowRegistry.resolve(flowName)
            if (resolved == null) {
                logError("Workflow definition not found: $flowName")
                return message.reply(
                    submitFlowRunInputResponse {
                        this.status = notFoundStatus("Workflow definition not found")
                    }
                )
            }

            val (flowBuilder, flowDomain) = resolved
            val workflow = flowBuilder.build()

            logInfo("Building controller for hibernated flow $flowName (run: $runId)")

            // Step 3: Create ControllerContext with state recovery and hibernation enabled
            val controller =
                workflow.buildController(
                    ControllerContext.create(
                        workflowId = flowId,
                        runId = runId,
                        workflowName = flowName,
                        eventAddress = VerticleAddress.FLOW_EVENTS_ADDRESS,
                        domain = flowDomain,
                        hibernateEnabled = true,
                        enableStateRecovery = true,
                    )
                )

            // Step 4: Deploy the controller
            val controllerAddress = createControllerAddress(runId)
            val deploymentId =
                VerticleDeployer(vertx)
                    .apply { addWorker { controller } }
                    .deployAll()
                    .deployedIds()
                    .first()

            logInfo("Controller deployed at $controllerAddress with deployment ID: $deploymentId")

            // Step 5: Load all events from database
            val eventRecords = flowRunEventsDao.findByRunId(runId)
            logInfo("Loaded ${eventRecords.size} events for run $runId")

            // Step 6: Convert to ControllerEvents and batch them
            val controllerEvents =
                eventRecords.map { eventRecord -> asControllerEvent(eventRecord, flowRunRecord) }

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
                    val errorMsg = response.errorMessage ?: "Unknown error"
                    logError("Failed to replay batch ${index + 1}: $errorMsg")
                    return message.reply(
                        submitFlowRunInputResponse {
                            this.status = internalErrorStatus("Failed to replay events: $errorMsg")
                        }
                    )
                }

                logInfo("Batch ${index + 1}/${batches.size} replayed successfully")
            }

            logInfo("All events replayed successfully, controller is now ready")

            // Step 8: Send the input to the controller
            sendInputToController(runId, body, message)
        } catch (e: Exception) {
            logError("Error recreating controller for run $runId: ${e.message}", e)
            message.reply(
                submitFlowRunInputResponse {
                    this.status = internalErrorStatus("Error recreating controller: ${e.message}")
                }
            )
        }
    }

    private fun batchEvents(
        events: List<metisloop.workflow.controller.ControllerEvent>
    ): List<List<metisloop.workflow.controller.ControllerEvent>> {
        val maxBatchSize = 1_000_000 // 1MB
        val batches = mutableListOf<List<metisloop.workflow.controller.ControllerEvent>>()
        var currentBatch = mutableListOf<metisloop.workflow.controller.ControllerEvent>()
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
