package metisloop.workflow.graph.verticle

import com.google.protobuf.GeneratedMessage
import io.vertx.core.eventbus.Message
import java.time.OffsetDateTime
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.ext.pack
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.graph.proto.NodeResult
import metisloop.workflow.graph.proto.nodeResult

/**
 * Special node verticle for handling workflow startup. Unlike regular nodes, this node receives the
 * input directly from the controller and converts it to events that initialize the aggregate state.
 */
@Suppress("unused")
abstract class StartNodeVerticle<INPUT : GeneratedMessage, EVENT : GeneratedMessage> :
    BaseNodeVerticle() {

    @MessageHandler
    fun onInitialiseInput(msg: Message<INPUT>) = doSafely {
        val events = onStart(msg.body())
        val nodeResult = nodeResult {
            this.nodeId = nodeConfig.nodeId
            this.nodeResultType = NodeResult.NodeResultType.NODE_RESULT_PROCESSED
            this.events.addAll(events.map { it.pack() })
            this.timestamp = OffsetDateTime.now().asProtoTimestamp()
        }
        publish(nodeConfig.resultAddress, nodeResult)
        logInfo(
            "processed input – published to ${nodeConfig.resultAddress} with ${events.size} events"
        )
    }

    abstract fun onStart(input: INPUT): List<EVENT>
}
