package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.time.OffsetDateTime
import java.util.*
import metisloop.services.flow.api.StartFlowRunRequest
import metisloop.services.flow.api.startFlowRunResponse
import metisloop.services.flow.app.FlowConst.VerticleAddress
import metisloop.services.flow.app.FlowContext
import metisloop.services.flow.app.api.ControllerDeployer
import metisloop.services.flow.app.api.ControllerDeploymentParams
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ProtoBytes
import metisloop.workflow.controller.startControllerRequest

@Suppress("unused")
class StartFlowRun(context: FlowContext) : BaseVerticle() {

    private val flowDao = context.daoFactory.createFlowDao()
    private val flowRunDao = context.daoFactory.createFlowRunsDao()
    private val flowRegistry = context.flowRegistry

    private lateinit var controllerDeployer: ControllerDeployer

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(VerticleAddress.START_FLOW_RUN_ADDRESS)
    }

    override suspend fun onStarted(config: JsonObject) {
        super.onStarted(config)
        controllerDeployer = ControllerDeployer(vertx, flowRegistry)
    }

    @MessageHandler
    suspend fun onStartFlowRun(message: Message<StartFlowRunRequest>) {
        val request = message.body()
        val flowId = request.flowId
        logInfo("Received request to run workflow: $flowId")

        // Retrieve flow details from database
        val flowRecord =
            flowDao.findByFlowId(flowId) ?: throw NotFoundException("Workflow not found: $flowId")

        val flowName = flowRecord.flowName!!
        val runId = UUID.randomUUID().toString()

        val hasOptions = request.hasOptions()

        val suspendOnInput =
            if (request.options.hasSuspendOnInput()) {
                request.options.suspendOnInput
            } else {
                false
            }

        val deployment =
            controllerDeployer.deploy(
                ControllerDeploymentParams(
                    flowId = flowId,
                    flowName = flowName,
                    runId = runId,
                    eventAddress = VerticleAddress.FLOW_EVENTS_ADDRESS,
                    suspendOnInput = suspendOnInput,
                    enableStateRecovery = false, // this is a fresh controller
                )
            )

        val runRef = if (hasOptions && request.options.hasRef()) request.options.ref else null

        flowRunDao.insert(
            flowId = flowId,
            flowRunId = runId,
            flowName = flowName,
            startedAt = OffsetDateTime.now(),
            ref = runRef,
            suspendOnInput = suspendOnInput,
        )

        // Recreate the envelope from stored bytes
        val flowInputEnvelope =
            if (flowRecord.flowInput != null) {
                ProtoBytes.parseFrom(flowRecord.flowInput)
            } else {
                ProtoBytes.getDefaultInstance()
            }

        send(
            deployment.controllerAddress,
            startControllerRequest { this.input = flowInputEnvelope },
        )

        message.reply(
            startFlowRunResponse {
                this.status = successStatus()
                this.runId = runId
            }
        )
    }
}
