package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.util.*
import metisloop.services.flow.api.CreateFlowRequest
import metisloop.services.flow.api.createFlowResponse
import metisloop.services.flow.app.FlowConst.VerticleAddress
import metisloop.services.flow.app.FlowContext
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.notFoundStatus
import metisloop.shared.proto.ext.successStatus

@Suppress("unused")
class CreateFlow(context: FlowContext) : BaseVerticle() {

    private val flowDao = context.daoFactory.createFlowDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(VerticleAddress.CREATE_FLOW_ADDRESS)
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

            notifySlack("Flow Created for ${request.flowName}", ":twisted_rightwards_arrows:")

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
}
