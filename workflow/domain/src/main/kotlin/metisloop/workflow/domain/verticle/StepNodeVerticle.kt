package metisloop.workflow.domain.verticle

import com.google.protobuf.GeneratedMessage
import io.vertx.core.eventbus.Message
import java.time.OffsetDateTime
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.pack
import metisloop.workflow.domain.NodeResult
import metisloop.workflow.domain.nodeResult

@Suppress("unused")
abstract class StepNodeVerticle<AGGREGATE : GeneratedMessage, EVENT : GeneratedMessage> :
    BaseNodeVerticle() {

    @MessageHandler
    fun onAggregate(msg: Message<AGGREGATE>) = doSafely {
        logInfo("processing message at ${nodeConfig.inputAddress}")
        val events = onStep(msg.body())
        val nodeResult = nodeResult {
            this.nodeId = nodeConfig.nodeId
            this.nodeResultType = NodeResult.NodeResultType.NODE_RESULT_PROCESSED
            this.events.addAll(events.map { it.pack() })
            this.timestamp = OffsetDateTime.now().asProtoTimestamp()
        }
        publish(nodeConfig.resultAddress, nodeResult)
        logInfo("processed – published to ${nodeConfig.resultAddress} with ${events.size} events")
    }

    abstract fun onStep(aggregate: AGGREGATE): List<EVENT>
}
