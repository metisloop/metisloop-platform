package metisloop.shared.proto.ext

import com.google.protobuf.Message
import com.google.protobuf.Parser
import metisloop.shared.proto.ProtoEnvelope

fun <T : Message> ProtoEnvelope.unpack(parser: Parser<T>): T {
    return parser.parseFrom(payload)
}
