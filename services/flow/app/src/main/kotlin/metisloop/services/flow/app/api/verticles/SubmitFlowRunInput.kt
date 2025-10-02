package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.time.OffsetDateTime
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import metisloop.services.flow.api.SubmitFlowRunInputRequest
import metisloop.services.flow.api.submitFlowRunInputResponse
import metisloop.services.flow.app.FlowConst.VerticleAddress
import metisloop.services.flow.app.FlowContext
import metisloop.services.flow.app.api.ControllerDeployer
import metisloop.services.flow.app.api.ControllerDeploymentParams
import metisloop.services.flow.app.api.asControllerEvent
import metisloop.services.flow.db.tables.records.FlowRunsRecord
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ProtoBytes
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

    override fun resolveAddresses(config: JsonObject) =
        listOf(VerticleAddress.SUBMIT_FLOW_RUN_INPUT_ADDRESS)

    override suspend fun onStarted(config: JsonObject) {
        super.onStarted(config)
        controllerDeployer = ControllerDeployer(vertx, flowRegistry)
    }

    @MessageHandler
    suspend fun onSubmitFlowRunInput(message: Message<SubmitFlowRunInputRequest>) {
        val request = message.body()
        val runId = request.runId
        val inputId = request.inputId

        if (inputId.isBlank()) throw ValidationException("Input ID is required")

        val flowRun =
            flowRunDao.findByFlowRunId(runId) ?: throw NotFoundException("Flow run not found")
        logInfo("Submitting input for flow run $runId")

        if (flowRun.suspendOnInput == true) {
            logInfo("Flow run $runId is suspended, recreating controller")
            recreateAndReplayController(inputId, request.input, flowRun)
        } else {
            sendInputToController(runId, inputId, request.input)
        }

        message.reply(submitFlowRunInputResponse { status = successStatus() })
    }

    private fun sendInputToController(runId: String, inputId: String, input: ProtoBytes) {
        val controllerAddress = createControllerAddress(runId)
        send(
            controllerAddress,
            submitInputControllerRequest {
                this.inputId = inputId
                this.input = input
            },
        )
        flowRunDao.updateByFlowRunId(runId, OffsetDateTime.now())
    }

    private suspend fun recreateAndReplayController(
        inputId: String,
        input: ProtoBytes,
        flowRun: FlowRunsRecord,
    ) {
        val flowRunId = flowRun.flowRunId!!
        val flowId = flowRun.flowId!!
        val suspendOnInput = flowRun.suspendOnInput ?: false

        logInfo("Recreating suspended controller for run $flowRunId (flow: $flowId)")

        val deployment =
            controllerDeployer.deploy(
                ControllerDeploymentParams(
                    flowId = flowId,
                    runId = flowRunId,
                    flowName = flowRun.flowName!!,
                    eventAddress = VerticleAddress.FLOW_EVENTS_ADDRESS,
                    suspendOnInput = suspendOnInput,
                    enableStateRecovery = suspendOnInput,
                )
            )

        logInfo(
            "Controller deployed at ${deployment.controllerAddress} with deployment ID: ${deployment.deploymentId}"
        )

        val events = loadControllerEvents(flowRunId, flowRun)
        val batches = batchEvents(events)
        logInfo("Split ${events.size} events into ${batches.size} batch(es)")

        sendReplayEvents(batches, deployment.controllerAddress)
        logInfo("All events replayed successfully, controller is ready")

        sendInputToController(flowRunId, inputId, input)
    }

    private suspend fun sendReplayEvents(
        batches: List<List<ControllerEvent>>,
        controllerAddress: String,
    ) {
        for ((index, batch) in batches.withIndex()) {
            val isFinalBatch = index == batches.lastIndex
            logInfo(
                "Sending batch ${index + 1}/${batches.size} with ${batch.size} events (final=$isFinalBatch)"
            )

            val response: ReplayControllerEventsResponse =
                request(
                    controllerAddress,
                    replayControllerEventsRequest {
                        controllerEvents.addAll(batch)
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
    }

    private suspend fun loadControllerEvents(
        runId: String,
        flowRun: FlowRunsRecord,
    ): List<ControllerEvent> {
        repeat(5) { attempt ->
            val events = flowRunEventsDao.findByRunId(runId)
            val lastEvent = events.last()

            val controllerEvent = asControllerEvent(lastEvent, flowRun)
            if (
                controllerEvent.hasLifecycleEvent() &&
                    controllerEvent.lifecycleEvent.hasFlowSuspended()
            ) {
                logInfo("Suspended event found after ${attempt + 1} attempt(s)")
                return events.map { asControllerEvent(it, flowRun) }
            }

            logInfo("Suspended event not found, retrying... (attempt ${attempt + 1}/5)")
            if (attempt < 4) delay(250.milliseconds)
        }

        throw IllegalStateException(
            "Flow run $runId did not reach suspended state after 5 attempts"
        )
    }

    private fun batchEvents(events: List<ControllerEvent>): List<List<ControllerEvent>> {
        val maxBatchSize = 1_000_000
        val batches = mutableListOf<MutableList<ControllerEvent>>()
        var currentBatch = mutableListOf<ControllerEvent>()
        var currentBatchSize = 0

        for (event in events) {
            val eventSize = event.serializedSize
            if (currentBatchSize + eventSize > maxBatchSize && currentBatch.isNotEmpty()) {
                batches.add(currentBatch)
                currentBatch = mutableListOf()
                currentBatchSize = 0
            }
            currentBatch.add(event)
            currentBatchSize += eventSize
        }

        if (currentBatch.isNotEmpty()) batches.add(currentBatch)
        return batches
    }
}
