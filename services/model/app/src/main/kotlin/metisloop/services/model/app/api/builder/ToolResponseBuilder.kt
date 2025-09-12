package metisloop.services.model.app.api.builder

import com.openai.models.chat.completions.ChatCompletionMessage
import io.vertx.core.json.JsonObject
import metisloop.services.model.app.api.SubmitGenerationResponse
import metisloop.services.model.app.api.ToolCall

/** Handles tool call response processing */
class ToolResponseBuilder {
    fun build(
        message: ChatCompletionMessage,
        builder: SubmitGenerationResponse.ChatResponse.Builder,
    ) {
        message.toolCalls().orElse(emptyList()).forEach { toolCall ->
            val function = toolCall.asFunction().function()
            val toolCallBuilder =
                ToolCall.newBuilder().setId(toolCall.asFunction().id()).setName(function.name())

            val argumentsJson = function.arguments()
            if (argumentsJson.isNotEmpty() && argumentsJson != "{}") {
                val jsonObject = JsonObject(argumentsJson)
                val arguments = jsonObject.associate { (key, value) -> key to value.toString() }
                toolCallBuilder.putAllArguments(arguments)
            }

            builder.addToolCalls(toolCallBuilder.build())
        }
    }
}
