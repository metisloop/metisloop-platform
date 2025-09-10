package metisloop.services.flow.app

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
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
import metisloop.workflow.flows.shared.FlowRegistry
import metisloop.workflow.graph.WorkflowPrinter

@Suppress("UNUSED", "UNCHECKED_CAST")
class FlowCommandVerticle(val flowRegistry: FlowRegistry) : BaseVerticle() {

    private val flows = mutableMapOf<String, FlowData>()
    private val runs = mutableMapOf<String, RunData>()

    data class FlowData(
        val flowId: String,
        val flowName: String,
        val envelope: ProtoEnvelope,
    )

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

        val flowData =
            FlowData(
                flowId = flowId,
                flowName = request.flowName,
                envelope = request.input,
            )

        flows[flowId] = flowData


        logInfo("Created new Flow with id $flowId")

        message.reply(
            createFlowResponse {
                this.status = successStatus()
                this.flowId = flowId
            }
        )
    }

    @MessageHandler
    suspend fun onStartFlowRun(message: Message<StartFlowRunRequest>) {
        val request = message.body()
        val flowId = request.flowId
        logInfo("Received request to run workflow: $flowId")

        val flowData = flows[flowId]
        if (flowData == null) {
            logError("Workflow not found: $flowId")
            return message.reply(startFlowRunResponse { this.status = notFoundStatus() })
        }

        val resolved = flowRegistry.resolve(flowData.flowName)
        if (resolved == null) {
            logError("Workflow definition not found: ${flowData.flowName}")
            return message.reply(startFlowRunResponse { this.status = notFoundStatus() })
        }

        val (builder, decoder) = resolved

        val flow = builder.build()

        logInfo("Graph structure for ${flowData.flowName} (flow: $flowId)")
        logInfo(WorkflowPrinter.printWorkflow(flow))

        val runId = UUID.randomUUID().toString()

        val controller =
            flow.buildController(
                ControllerContext.create(
                    flowId,
                    runId,
                    flowData.flowName,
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

        send(startControllerAddress, startControllerRequest { this.input = flowData.envelope })

        message.reply(
            startFlowRunResponse {
                this.status = successStatus()
                this.runId = runId
            }
        )
    }

    @MessageHandler
    fun onCancelFlowRun(message: Message<CancelFlowRunRequest>) {
        val runId = message.body().runId
        logInfo("Cancelling run $runId")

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

        message.reply(cancelFlowRunResponse { this.status = successStatus() })
    }

    @MessageHandler
    fun onSubmitFlowRunInput(message: Message<SubmitFlowRunInputRequest>) {
        val body = message.body()
        val runId = body.runId
        logInfo("Submitting Response Input Request for run $runId")

        val runData = runs[runId]
        if (runData == null) {
            logError("Run not found: $runId")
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

        message.reply(submitFlowRunInputResponse { this.status = successStatus() })
    }
}
