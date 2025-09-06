package metisloop.workflow.controller

import com.google.protobuf.GeneratedMessage
import metisloop.shared.proto.ProtoEnvelope

interface Domain<INPUT : GeneratedMessage, AGGREGATE : GeneratedMessage, EVENT : GeneratedMessage> {
    fun unpackAggregate(envelope: ProtoEnvelope): AGGREGATE

    fun unpackEvent(envelope: ProtoEnvelope): EVENT

    fun unpackInput(envelope: ProtoEnvelope): INPUT

    fun applyEvent(aggregate: AGGREGATE, event: EVENT): AGGREGATE

    fun createEmptyAggregate(): AGGREGATE
}
