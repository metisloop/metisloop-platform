package metisloop.shared.lib.ext

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import com.github.victools.jsonschema.generator.OptionPreset
import com.github.victools.jsonschema.generator.SchemaGenerator
import com.github.victools.jsonschema.generator.SchemaGeneratorConfigBuilder
import com.github.victools.jsonschema.generator.SchemaVersion
import com.google.protobuf.Struct
import com.google.protobuf.util.JsonFormat
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass

private val schemaConfig =
    SchemaGeneratorConfigBuilder(SchemaVersion.DRAFT_2020_12, OptionPreset.PLAIN_JSON).build()

private val threadLocalGenerator: ThreadLocal<SchemaGenerator> =
    ThreadLocal.withInitial { SchemaGenerator(schemaConfig) }

private val schemaCache = ConcurrentHashMap<KClass<*>, JsonNode>()

val typeMapper = jacksonObjectMapper().registerKotlinModule()

inline fun <reified T : Any> T.toJsonSchema(): JsonNode = toJsonSchema(T::class)

inline fun <reified T : Any> T.toJson(): String = typeMapper.writeValueAsString(this)

inline fun <reified T : Any> T.toJsonStruct(): Struct {
    val json = typeMapper.writeValueAsString(this)
    val structBuilder = Struct.newBuilder()
    JsonFormat.parser().merge(json, structBuilder)
    return structBuilder.build()
}

fun toJsonSchema(type: KClass<*>): JsonNode {
    val jsonSchema =
        schemaCache.computeIfAbsent(type) { threadLocalGenerator.get().generateSchema(it.java) }
    return applyRequiredFieldsRecursively(jsonSchema)
}

private fun applyRequiredFieldsRecursively(node: JsonNode): JsonNode {
    if (node !is ObjectNode) return node

    val properties = node.get("properties") as? ObjectNode
    if (properties != null) {
        val required = node.putArray("required")
        properties.fieldNames().forEach { required.add(it) }
        node.put("additionalProperties", false)
    }

    node.fieldNames().forEach { key ->
        when (val child = node.get(key)) {
            is ObjectNode -> {
                // Recursively apply to nested objects
                applyRequiredFieldsRecursively(child)
            }
            is ArrayNode -> {
                // Recursively apply to objects within arrays
                child.forEach { arrayItem ->
                    if (arrayItem is ObjectNode) {
                        applyRequiredFieldsRecursively(arrayItem)
                    }
                }
            }
        }
    }

    return node
}
