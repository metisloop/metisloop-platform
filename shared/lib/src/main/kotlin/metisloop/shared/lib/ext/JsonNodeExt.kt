package metisloop.shared.lib.ext

import com.fasterxml.jackson.databind.JsonNode
import com.google.protobuf.Struct
import com.google.protobuf.util.JsonFormat

private val jsonParserThreadLocal = ThreadLocal.withInitial { JsonFormat.parser() }

fun JsonNode.toStruct(): Struct =
    Struct.newBuilder()
        .also { jsonParserThreadLocal.get().merge(this.toPrettyString(), it) }
        .build()
