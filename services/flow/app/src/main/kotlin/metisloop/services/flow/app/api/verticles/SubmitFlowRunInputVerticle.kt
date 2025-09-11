package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.FlowConst.VerticleAddress
import metisloop.services.flow.api.SubmitFlowRunInputRequest
import metisloop.services.flow.api.submitFlowRunInputResponse
import metisloop.services.flow.app.FlowContext
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.notFoundStatus
import metisloop.shared.proto.ext.successStatus
import metisloop.workflow.controller.createControllerAddress
import metisloop.workflow.controller.submitInputControllerRequest

@Suppress("unused")
class SubmitFlowRunInputVerticle(context: FlowContext) : BaseVerticle() {

    private val flowRunDao = context.daoFactory.createFlowRunDao()

    override fun resolveAddress(config: JsonObject): String {
        return VerticleAddress.SUBMIT_FLOW_RUN_INPUT_ADDRESS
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
