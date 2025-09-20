package metisloop.shared.lib.ext

import com.google.protobuf.Message
import com.google.protobuf.Parser
import metisloop.shared.proto.ProtoBytes

fun <T : Message> ProtoBytes.unpack(parser: Parser<T>): T {
    return parser.parseFrom(payload)
}
