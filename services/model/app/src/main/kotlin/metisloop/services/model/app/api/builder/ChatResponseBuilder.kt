package metisloop.services.model.app.api.builder

import com.google.protobuf.Struct
import com.google.protobuf.util.JsonFormat
import com.openai.models.chat.completions.ChatCompletionMessage
import metisloop.services.model.app.api.SubmitGenerationResponse

/** Handles chat content response processing (text vs JSON) */
class ChatResponseBuilder {
    fun build(
        isJsonResponse: Boolean,
        message: ChatCompletionMessage,
        builder: SubmitGenerationResponse.ChatResponse.Builder,
    ) {
        message.content().orElse(null)?.let { content ->
            if (isJsonResponse) {
                val structBuilder = Struct.newBuilder()
                JsonFormat.parser().merge(content, structBuilder)
                builder.setJsonResponse(structBuilder.build())
            } else {
                builder.setTextResponse(content)
            }
        }
    }
}
