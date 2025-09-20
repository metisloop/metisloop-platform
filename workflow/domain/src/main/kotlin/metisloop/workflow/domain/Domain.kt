package metisloop.workflow.domain

import com.google.protobuf.GeneratedMessage
import metisloop.shared.proto.ProtoBytes

interface Domain<INPUT : GeneratedMessage, AGGREGATE : GeneratedMessage, EVENT : GeneratedMessage> {
    fun unpackAggregate(envelope: ProtoBytes): AGGREGATE

    fun unpackEvent(envelope: ProtoBytes): EVENT

    fun unpackInput(envelope: ProtoBytes): INPUT

    fun applyEvent(aggregate: AGGREGATE, event: EVENT): AGGREGATE

    fun createEmptyAggregate(): AGGREGATE
}
