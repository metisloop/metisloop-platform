package metisloop.services.model.app.api.tools

import io.modelcontextprotocol.kotlin.sdk.Tool as McpTool
import io.modelcontextprotocol.kotlin.sdk.client.Client
import io.modelcontextprotocol.kotlin.sdk.shared.Transport
import io.vertx.core.json.JsonObject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import metisloop.services.model.app.api.ParameterSchema
import metisloop.services.model.app.api.Tool
import metisloop.services.model.app.api.ToolCall
import metisloop.services.model.app.api.tool
import org.slf4j.Logger
import org.slf4j.LoggerFactory

open class McpToolClient(private val client: Client, private val transport: Transport) :
    McpToolProvider {

    private val logger: Logger = LoggerFactory.getLogger(McpToolClient::class.java)
    private var connected = false
    private var toolSchemas: Map<String, McpTool> = emptyMap()

    override suspend fun connect() {
        io { client.connect(transport) }
        connected = true
    }

    override suspend fun disconnect() {
        if (connected) {
            io { client.close() }
            connected = false
        }
    }

    override suspend fun retrieveTools(): List<Tool> {
        requireConnected()

        return io {
            val mcpTools =
                client.listTools()?.tools ?: error("Failed to retrieve tools from MCP client")

            toolSchemas = mcpTools.associateBy { it.name }

            mcpTools.map { mcpTool ->
                logger.info("Discovered MCP tool: $mcpTool")
                asApiTool(mcpTool)
            }
        }
    }

    override suspend fun execute(toolCall: ToolCall): String {
        requireConnected()

        val name = toolCall.name
        val arguments = convertArgumentTypes(toolCall)

        logger.info(
            "[${client.serverVersion?.name}] Executing MCP tool: $name with arguments: $arguments"
        )

        val result = withTimeout(30.seconds) { io { client.callTool(name, arguments) } }

        val content = result?.content.orEmpty()
        logger.info(
            "[${client.serverVersion?.name}] MCP client.callTool returned ${content.size} content items"
        )

        return if (content.isNotEmpty()) {
            content.joinToString("\n") { it.toString() }
        } else {
            "No content returned from MCP tool: $name"
        }
    }

    private fun asApiTool(mcpTool: McpTool): Tool = tool {
        name = mcpTool.name
        description = mcpTool.description ?: "MCP tool: ${mcpTool.name}"

        mcpTool.inputSchema.properties.forEach { (paramName, paramSchema) ->
            parameterSchemas[paramName] = parseSchemaFromJson(JsonObject(paramSchema.toString()))
        }
    }

    private fun parseSchemaFromJson(schemaJson: JsonObject): ParameterSchema =
        ParameterSchema.newBuilder()
            .apply {
                setType(schemaJson.getString("type") ?: "string")
                schemaJson.getString("description")?.let(::setDescription)

                schemaJson.getJsonObject("items")?.let { setItems(parseSchemaFromJson(it)) }

                schemaJson.getJsonObject("properties")?.forEach { (propName, propSchema) ->
                    putProperties(propName, parseSchemaFromJson(propSchema as JsonObject))
                }

                schemaJson.getJsonArray("required")?.forEach { addRequired(it.toString()) }
                schemaJson.getJsonArray("enum")?.forEach { addEnumValues(it.toString()) }
            }
            .build()

    private fun requireConnected() {
        check(connected) { "MCP client is not connected" }
    }

    private fun convertArgumentTypes(toolCall: ToolCall): Map<String, Any?> {
        val toolSchema =
            toolSchemas[toolCall.name] ?: return convertToJsonElements(toolCall.argumentsMap)

        return toolCall.argumentsMap.mapValues { (paramName, paramValue) ->
            val paramSchema = toolSchema.inputSchema.properties[paramName]
            if (paramSchema != null) {
                convertParameterValue(paramValue, paramSchema)
            } else {
                convertToJsonElement(paramValue)
            }
        }
    }

    private fun convertParameterValue(value: String, paramSchema: Any): Any? {
        val schemaJson = JsonObject(paramSchema.toString())
        return when (schemaJson.getString("type")) {
            "integer",
            "number" -> {
                val numeric = value.toIntOrNull() ?: value.toDoubleOrNull()
                numeric?.let(::JsonPrimitive) ?: JsonPrimitive(value)
            }
            "boolean" -> {
                val bool =
                    when (value.lowercase()) {
                        "true",
                        "1",
                        "yes" -> true
                        "false",
                        "0",
                        "no" -> false
                        else -> null
                    }
                bool?.let(::JsonPrimitive) ?: JsonPrimitive(value)
            }
            "array" -> {
                if (value.startsWith("[") && value.endsWith("]")) {
                    Json.parseToJsonElement(value).let {
                        it as? JsonArray ?: JsonArray(listOf(JsonPrimitive(value)))
                    }
                } else {
                    JsonArray(listOf(JsonPrimitive(value)))
                }
            }
            else -> JsonPrimitive(value)
        }
    }

    protected fun convertToJsonElements(arguments: Map<String, String>): Map<String, Any?> =
        arguments.mapValues { convertToJsonElement(it.value) }

    protected fun convertToJsonElement(value: String): JsonElement =
        when {
            value.equals("null", true) -> JsonNull
            value.equals("true", true) -> JsonPrimitive(true)
            value.equals("false", true) -> JsonPrimitive(false)
            value.toIntOrNull() != null -> JsonPrimitive(value.toInt())
            value.toDoubleOrNull() != null -> JsonPrimitive(value.toDouble())
            value.startsWith("[") && value.endsWith("]") -> {
                val parsed = Json.parseToJsonElement(value)
                parsed as? JsonArray ?: JsonPrimitive(value)
            }
            else -> JsonPrimitive(value)
        }

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }
}
