package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.time.OffsetDateTime
import metisloop.services.flow.FlowConst.VerticleAddress
import metisloop.services.flow.api.CancelFlowRunRequest
import metisloop.services.flow.api.cancelFlowRunResponse
import metisloop.services.flow.app.FlowContext
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.successStatus
import metisloop.workflow.controller.cancelControllerRequest
import metisloop.workflow.controller.createControllerAddress

@Suppress("unused")
class CancelFlowRunVerticle(context: FlowContext) : BaseVerticle() {

    private val flowRunDao = context.daoFactory.createFlowRunsDao()

    override fun resolveAddress(config: JsonObject): String {
        return VerticleAddress.CANCEL_FLOW_RUN_ADDRESS
    }

    @MessageHandler
    suspend fun onCancelFlowRun(message: Message<CancelFlowRunRequest>) {
        val runId = message.body().runId
        logInfo("Cancelling run $runId")

        try {
            // Check if flow run exists in database
            val flowRunRecord = flowRunDao.findByFlowRunId(runId)
            if (flowRunRecord == null) {
                logError("Flow run not found in database: $runId")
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
}
