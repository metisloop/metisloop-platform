package metisloop.shared.lib.ext

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.google.protobuf.Struct
import com.google.protobuf.util.JsonFormat
import kotlin.reflect.KClass

private val printerThreadLocal = ThreadLocal.withInitial { JsonFormat.printer() }
private val structMapper: ObjectMapper =
    jacksonObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)

fun <T : Any> Struct.toType(type: KClass<T>): T {
    val json = printerThreadLocal.get().print(this)
    return structMapper.readValue(json, type.java)
}
