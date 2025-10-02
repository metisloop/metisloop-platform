package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.ListPendingFlowRunInputsRequest
import metisloop.services.flow.api.ListPendingFlowRunInputsResponse
import metisloop.services.flow.api.listPendingFlowRunInputsResponse
import metisloop.services.flow.app.FlowConst.VerticleAddress
import metisloop.services.flow.app.FlowContext
import metisloop.services.flow.db.tables.records.FlowRunInputsRecord
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ListPendingFlowRunInputs(context: FlowContext) : BaseVerticle() {

    private val flowRunInputsDao = context.daoFactory.createFlowRunInputsDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(VerticleAddress.LIST_PENDING_FLOW_RUN_INPUTS_ADDRESS)
    }

    @MessageHandler
    suspend fun onListPendingFlowRunInputs(message: Message<ListPendingFlowRunInputsRequest>) {
        val request = message.body()
        logInfo("Received request to list pending flow run inputs for run_id: ${request.runId}")

        val pendingInputs = flowRunInputsDao.findPendingByFlowRunId(request.runId)

        logInfo("Found ${pendingInputs.size} pending inputs for run_id: ${request.runId}")

        message.reply(
            listPendingFlowRunInputsResponse {
                this.status = successStatus()
                this.inputs.addAll(pendingInputs.map { it.toPendingFlowRunInput() })
            }
        )
    }

    private fun FlowRunInputsRecord.toPendingFlowRunInput():
        ListPendingFlowRunInputsResponse.PendingFlowRunInput {
        return ListPendingFlowRunInputsResponse.PendingFlowRunInput.newBuilder()
            .apply {
                this.inputId = this@toPendingFlowRunInput.inputId ?: ""
                this.nodeId = this@toPendingFlowRunInput.nodeId ?: ""
                this@toPendingFlowRunInput.createdAt?.let { this.createdAt = it.asProtoTimestamp() }
            }
            .build()
    }
}
