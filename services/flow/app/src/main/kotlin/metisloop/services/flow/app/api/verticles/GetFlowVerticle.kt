package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.FlowConst.VerticleAddress
import metisloop.services.flow.api.GetFlowRequest
import metisloop.services.flow.api.flow
import metisloop.services.flow.api.getFlowResponse
import metisloop.services.flow.app.FlowContext
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.notFoundStatus
import metisloop.shared.proto.ext.successStatus

@Suppress("unused")
class GetFlowVerticle(context: FlowContext) : BaseVerticle() {

    private val flowDao = context.daoFactory.createFlowDao()

    override fun resolveAddress(config: JsonObject): String {
        return VerticleAddress.GET_FLOW_ADDRESS
    }

    @MessageHandler
    suspend fun onGetFlow(message: Message<GetFlowRequest>) {
        val request = message.body()
        logInfo("Received request to get flow: ${request.flowId}")

        val flowRecord = flowDao.findByFlowId(request.flowId)

        if (flowRecord == null) {
            logInfo("Flow not found for ID: ${request.flowId}")
            message.reply(getFlowResponse { this.status = notFoundStatus() })
            return
        }

        logInfo("Found flow with ID: ${request.flowId}")
        message.reply(
            getFlowResponse {
                this.status = successStatus()
                this.flow = flow {
                    this.id = flowRecord.flowId ?: ""
                    this.flowName = flowRecord.flowName ?: ""
                    flowRecord.createdAt?.let { timestamp ->
                        this.createdAt = timestamp.asProtoTimestamp()
                    }
                }
            }
        )
    }
}
