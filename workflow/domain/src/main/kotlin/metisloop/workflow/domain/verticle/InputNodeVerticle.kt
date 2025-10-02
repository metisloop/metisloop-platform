package metisloop.workflow.domain.verticle

import com.google.protobuf.GeneratedMessage
import io.vertx.core.eventbus.Message
import java.time.OffsetDateTime
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.ext.pack
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.domain.Domain
import metisloop.workflow.domain.InputNodePayload
import metisloop.workflow.domain.NodeResult
import metisloop.workflow.domain.nodeResult

@Suppress("UNUSED", "UNCHECKED_CAST")
abstract class InputNodeVerticle<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
> : BaseNodeVerticle() {

    private lateinit var domain: Domain<INPUT, AGGREGATE, EVENT>

    fun setDomain(domain: Domain<INPUT, AGGREGATE, EVENT>) {
        this.domain = domain
    }

    @MessageHandler
    fun onRequestInput(msg: Message<AGGREGATE>) = doSafely {
        val requestInputEvent = buildInputEvent(msg.body())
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
    fun onResponseInput(msg: Message<InputNodePayload>) = doSafely {
        val payload = msg.body()
        val aggregate = domain.unpackAggregate(payload.aggregate)
        val input = domain.unpackInput(payload.input)

        val event = handleInputResponse(aggregate, input)
        val nodeResult = nodeResult {
            this.nodeId = nodeConfig.nodeId
            this.nodeResultType = NodeResult.NodeResultType.NODE_RESULT_PROCESSED
            this.events.add(event.pack())
            this.timestamp = OffsetDateTime.now().asProtoTimestamp()
        }
        publish(nodeConfig.resultAddress, nodeResult)
        logInfo("processed – published to ${nodeConfig.resultAddress}")
    }

    abstract fun buildInputEvent(aggregate: AGGREGATE): EVENT

    abstract fun handleInputResponse(aggregate: AGGREGATE, input: INPUT): EVENT
}
