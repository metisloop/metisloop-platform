package metisloop.services.flow.app

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.time.OffsetDateTime
import java.util.*
import metisloop.services.flow.FlowConst.VerticleAddress
import metisloop.services.flow.api.CancelFlowRunRequest
import metisloop.services.flow.api.CreateFlowRequest
import metisloop.services.flow.api.StartFlowRunRequest
import metisloop.services.flow.api.SubmitFlowRunInputRequest
import metisloop.services.flow.api.cancelFlowRunResponse
import metisloop.services.flow.api.createFlowResponse
import metisloop.services.flow.api.startFlowRunResponse
import metisloop.services.flow.api.submitFlowRunInputResponse
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.lib.verticle.VerticleDeployer
import metisloop.shared.proto.ProtoEnvelope
import metisloop.shared.proto.ext.notFoundStatus
import metisloop.shared.proto.ext.successStatus
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.cancelControllerRequest
import metisloop.workflow.controller.createControllerAddress
import metisloop.workflow.controller.ext.buildController
import metisloop.workflow.controller.startControllerRequest
import metisloop.workflow.controller.submitInputControllerRequest
import metisloop.workflow.graph.WorkflowPrinter

@Suppress("UNUSED", "UNCHECKED_CAST")
class FlowCommandVerticle(context: FlowContext) : BaseVerticle() {

    private val flowRegistry = context.flowRegistry
    private val flowDao = context.daoFactory.createFlowDao()
    private val flowRunDao = context.daoFactory.createFlowRunDao()

    private val runs = mutableMapOf<String, RunData>()

    data class RunData(
        val runId: String,
        val flowId: String,
        val controllerVerticleId: String? = null,
    )

    override fun resolveAddress(config: JsonObject): String {
        return VerticleAddress.WORKFLOW_COMMAND_ADDRESS
    }

    @MessageHandler
    suspend fun onCreateFlow(message: Message<CreateFlowRequest>) {
        val request = message.body()
        logInfo("Received request to create flow: $request")
        val flowId = UUID.randomUUID().toString()

        try {
            // Serialize the flow input envelope to bytes
            val flowInputBytes = request.input.toByteArray()

            // Persist the flow in the database
            flowDao.insert(flowId = flowId, flowName = request.flowName, flowInput = flowInputBytes)

            logInfo("Created new Flow with id $flowId")

            message.reply(
                createFlowResponse {
                    this.status = successStatus()
                    this.flowId = flowId
                }
            )
        } catch (e: Exception) {
            logError("Failed to create flow: ${e.message}", e)
            message.reply(createFlowResponse { this.status = notFoundStatus() })
        }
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

            val (builder, decoder) = resolved
            val flow = builder.build()

            logInfo("Graph structure for $flowName (flow: $flowId)")
            logInfo(WorkflowPrinter.printWorkflow(flow))

            val runId = UUID.randomUUID().toString()

            // Persist the flow run in the database
            flowRunDao.insert(flowId = flowId, flowRunId = runId, startedAt = OffsetDateTime.now())

            val controller =
                flow.buildController(
                    ControllerContext.create(
                        flowId,
                        runId,
                        flowName,
                        VerticleAddress.WORKFLOW_EVENTS_ADDRESS,
                        decoder,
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

            val runData =
                RunData(runId = runId, flowId = flowId, controllerVerticleId = deploymentId)
            runs[runId] = runData

            // Recreate the envelope from stored bytes
            val flowInputEnvelope =
                if (flowRecord.flowInput != null) {
                    ProtoEnvelope.parseFrom(flowRecord.flowInput)
                } else {
                    ProtoEnvelope.getDefaultInstance()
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

    @MessageHandler
    suspend fun onCancelFlowRun(message: Message<CancelFlowRunRequest>) {
        val runId = message.body().runId
        logInfo("Cancelling run $runId")

        try {
            val runData = runs[runId]
            if (runData == null) {
                logError("Run not found: $runId")
                return message.reply(cancelFlowRunResponse { this.status = successStatus() })
            }

            val controllerAddress = createControllerAddress(runId)

            send(
                controllerAddress,
                cancelControllerRequest {
                    this.force = true
                    this.reason = "User Cancelled"
                },
            )

            // Mark the flow run as completed (cancelled)
            flowRunDao.markCompleted(runId, OffsetDateTime.now())

            message.reply(cancelFlowRunResponse { this.status = successStatus() })
        } catch (e: Exception) {
            logError("Failed to cancel flow run: ${e.message}", e)
            message.reply(cancelFlowRunResponse { this.status = successStatus() })
        }
    }

    @MessageHandler
    suspend fun onSubmitFlowRunInput(message: Message<SubmitFlowRunInputRequest>) {
        val body = message.body()
        val runId = body.runId
        logInfo("Submitting Response Input Request for run $runId")

        try {
            // Check if flow run exists in database
            val flowRunRecord = flowRunDao.findByFlowRunId(runId)
            if (flowRunRecord == null) {
                logError("Flow run not found in database: $runId")
                return message.reply(submitFlowRunInputResponse { this.status = notFoundStatus() })
            }

            val runData = runs[runId]
            if (runData == null) {
                logError("Run not found in memory: $runId")
                return message.reply(submitFlowRunInputResponse { this.status = notFoundStatus() })
            }

            val controllerAddress = createControllerAddress(runId)

            send(
                controllerAddress,
                submitInputControllerRequest() {
                    this.inputId = body.inputId
                    this.input = body.input
                },
            )

            // Update the flow run's updated_at timestamp
            flowRunDao.updateByFlowRunId(runId)

            message.reply(submitFlowRunInputResponse { this.status = successStatus() })
        } catch (e: Exception) {
            logError("Failed to submit flow run input: ${e.message}", e)
            message.reply(submitFlowRunInputResponse { this.status = notFoundStatus() })
        }
    }
}
