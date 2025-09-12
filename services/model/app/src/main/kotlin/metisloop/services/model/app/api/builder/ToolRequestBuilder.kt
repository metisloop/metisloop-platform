package metisloop.services.model.app.api.builder

import com.openai.core.JsonValue
import com.openai.models.FunctionDefinition
import com.openai.models.FunctionParameters
import com.openai.models.chat.completions.ChatCompletionCreateParams
import com.openai.models.chat.completions.ChatCompletionFunctionTool
import metisloop.services.model.app.api.ChatGenerationRequest
import metisloop.services.model.app.api.ParameterSchema
import metisloop.services.model.app.api.Tool

/** Handles all tool-related operations */
class ToolRequestBuilder {
    fun build(builder: ChatCompletionCreateParams.Builder, chatRequest: ChatGenerationRequest) {
        if (chatRequest.toolsCount > 0) {
            chatRequest.toolsList.forEach { tool ->
                builder.addTool(createChatCompletionTool(tool))
            }
        }
    }

    private fun createChatCompletionTool(tool: Tool): ChatCompletionFunctionTool {
        return ChatCompletionFunctionTool.builder()
            .function(
                FunctionDefinition.builder()
                    .name(tool.name)
                    .apply { if (tool.hasDescription()) description(tool.description) }
                    .parameters(
                        FunctionParameters.builder()
                            .apply {
                                putAdditionalProperty("type", JsonValue.from("object"))
                                if (tool.parameterSchemasCount > 0) {
                                    val properties =
                                        tool.parameterSchemasMap.mapValues { (_, schema) ->
                                            convertParameterSchema(schema)
                                        }
                                    putAdditionalProperty("properties", JsonValue.from(properties))

                                    // Extract required fields from schemas
                                    val requiredFields =
                                        tool.parameterSchemasMap.values
                                            .flatMap { it.requiredList }
                                            .distinct()
                                    if (requiredFields.isNotEmpty()) {
                                        putAdditionalProperty(
                                            "required",
                                            JsonValue.from(requiredFields),
                                        )
                                    }

                                    putAdditionalProperty(
                                        "additionalProperties",
                                        JsonValue.from(false),
                                    )
                                } else {
                                    putAdditionalProperty(
                                        "properties",
                                        JsonValue.from(emptyMap<String, Any>()),
                                    )
                                }
                            }
                            .build()
                    )
                    .build()
            )
            .build()
    }

    private fun convertParameterSchema(schema: ParameterSchema): Map<String, Any> {
        val result = mutableMapOf<String, Any>("type" to schema.type)

        if (schema.hasDescription()) {
            result["description"] = schema.description
        }

        // Handle array items - this is the key fix for OpenAI schema validation
        if (schema.type == "array" && schema.hasItems()) {
            result["items"] = convertParameterSchema(schema.items)
        }

        // Handle object properties
        if (schema.type == "object" && schema.propertiesCount > 0) {
            result["properties"] =
                schema.propertiesMap.mapValues { (_, propSchema) ->
                    convertParameterSchema(propSchema)
                }
            if (schema.requiredCount > 0) {
                result["required"] = schema.requiredList
            }
        }

        // Handle enum values
        if (schema.enumValuesCount > 0) {
            result["enum"] = schema.enumValuesList
        }

        return result
    }
}
