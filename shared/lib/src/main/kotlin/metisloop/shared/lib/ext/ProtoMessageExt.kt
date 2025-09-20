package metisloop.shared.lib.ext

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import com.google.protobuf.Message
import com.google.protobuf.util.JsonFormat
import metisloop.shared.proto.ProtoBytes
import metisloop.shared.proto.protoBytes

private val objectMapper = ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT)

fun Message.prettyPrint(): String {
    val json = JsonFormat.printer().print(this)
    val tree = objectMapper.readTree(json)
    return objectMapper.writeValueAsString(tree)
}

fun Message.pack(): ProtoBytes {
    return protoBytes { this.payload = toByteString() }
}
