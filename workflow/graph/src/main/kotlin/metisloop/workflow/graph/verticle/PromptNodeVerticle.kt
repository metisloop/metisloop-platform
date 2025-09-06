package metisloop.workflow.graph.verticle

import com.google.protobuf.GeneratedMessage
import io.vertx.core.eventbus.Message
import java.time.OffsetDateTime
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.ext.pack
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.graph.proto.NodeResult
import metisloop.workflow.graph.proto.nodeResult

@Suppress("unused")
abstract class PromptNodeVerticle<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
> : BaseNodeVerticle() {

    @MessageHandler
    fun onRequestInput(msg: Message<AGGREGATE>) = doSafely {
        val requestInputEvent = buildPromptEvent(msg.body())
        val nodeResult = nodeResult {
            this.nodeId = nodeConfig.nodeId
            this.nodeResultType = NodeResult.NodeResultType.NODE_RESULT_INPUT_REQUESTED
            this.events.add(requestInputEvent.pack())
            this.timestamp = OffsetDateTime.now().asProtoTimestamp()
        }
        publish(nodeConfig.resultAddress, nodeResult)
        logInfo("requested input – published to ${nodeConfig.resultAddress}")
    }

    @MessageHandler
    fun onResponseInput(msg: Message<INPUT>) = doSafely {
        val event = handlePromptResponse(msg.body())
        val nodeResult = nodeResult {
            this.nodeId = nodeConfig.nodeId
            this.nodeResultType = NodeResult.NodeResultType.NODE_RESULT_PROCESSED
            this.events.add(event.pack())
            this.timestamp = OffsetDateTime.now().asProtoTimestamp()
        }
        publish(nodeConfig.resultAddress, nodeResult)
        logInfo("processed – published to ${nodeConfig.resultAddress}")
    }

    abstract fun buildPromptEvent(aggregate: AGGREGATE): EVENT

    abstract fun handlePromptResponse(input: INPUT): EVENT
}
