package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.time.OffsetDateTime
import java.util.*
import metisloop.services.flow.api.StartFlowRunRequest
import metisloop.services.flow.api.startFlowRunResponse
import metisloop.services.flow.app.FlowConst.VerticleAddress
import metisloop.services.flow.app.FlowContext
import metisloop.shared.lib.ext.notFoundStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.lib.verticle.VerticleDeployer
import metisloop.shared.proto.ProtoBytes
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.createControllerAddress
import metisloop.workflow.controller.ext.buildController
import metisloop.workflow.controller.startControllerRequest
import metisloop.workflow.graph.WorkflowPrinter

@Suppress("unused")
class StartFlowRun(context: FlowContext) : BaseVerticle() {

    private val flowRegistry = context.flowRegistry
    private val flowDao = context.daoFactory.createFlowDao()
    private val flowRunDao = context.daoFactory.createFlowRunsDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(VerticleAddress.START_FLOW_RUN_ADDRESS)
    }

    @MessageHandler
    suspend fun onStartFlowRun(message: Message<StartFlowRunRequest>) {
        val request = message.body()
        val flowId = request.flowId
        logInfo("Received request to run workflow: $flowId")

        try {
            // Retrieve flow details from database
            val flowRecord = flowDao.findByFlowId(flowId)
            if (flowRecord == null) {
                logError("Workflow not found: $flowId")
                return message.reply(startFlowRunResponse { this.status = notFoundStatus() })
            }

            val flowName = flowRecord.flowName!!
            val resolved = flowRegistry.resolve(flowName)
            if (resolved == null) {
                logError("Workflow definition not found: $flowName")
                return message.reply(startFlowRunResponse { this.status = notFoundStatus() })
            }

            val (flowBuilder, flowDomain) = resolved
            val flow = flowBuilder.build()

            logInfo("Graph structure for $flowName (flow: $flowId)")
            logInfo(WorkflowPrinter.printWorkflow(flow))

            val runId = UUID.randomUUID().toString()

            // Extract hibernation flag from request options
            val enableHibernation =
                if (request.hasOptions() && request.options.hasEnableHibernation()) {
                    request.options.enableHibernation
                } else {
                    false
                }

            // Persist the flow run in the database. Initial state is queued.
            val ref = if (request.hasRef()) request.ref else null
            flowRunDao.insert(
                flowId = flowId,
                flowRunId = runId,
                flowName = flowName,
                startedAt = OffsetDateTime.now(),
                ref = ref,
                enableHibernation = enableHibernation,
            )

            val controller =
                flow.buildController(
                    ControllerContext.create(
                        workflowId = flowId,
                        runId = runId,
                        workflowName = flowName,
                        eventAddress = VerticleAddress.FLOW_EVENTS_ADDRESS,
                        domain = flowDomain,
                        hibernateEnabled = enableHibernation,
                    )
                )

            val startControllerAddress = createControllerAddress(runId)

            val deploymentId =
                VerticleDeployer(vertx)
                    .apply { addWorker { controller } }
                    .deployAll()
                    .deployedIds()
                    .first()

            logInfo(
                "Controller deployed at address: $startControllerAddress with deployment ID: $deploymentId"
            )

            // Recreate the envelope from stored bytes
            val flowInputEnvelope =
                if (flowRecord.flowInput != null) {
                    ProtoBytes.parseFrom(flowRecord.flowInput)
                } else {
                    ProtoBytes.getDefaultInstance()
                }

            send(startControllerAddress, startControllerRequest { this.input = flowInputEnvelope })

            message.reply(
                startFlowRunResponse {
                    this.status = successStatus()
                    this.runId = runId
                }
            )
        } catch (e: Exception) {
            logError("Failed to start flow run: ${e.message}", e)
            message.reply(startFlowRunResponse { this.status = notFoundStatus() })
        }
    }
}
