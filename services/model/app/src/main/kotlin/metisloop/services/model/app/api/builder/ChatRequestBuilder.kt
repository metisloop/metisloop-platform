package metisloop.services.model.app.api.builder

import com.google.protobuf.util.JsonFormat
import com.openai.models.chat.completions.*
import io.vertx.core.json.JsonObject
import java.util.Base64
import metisloop.services.model.api.ChatGenerationRequest
import metisloop.services.model.api.ChatGenerationRequest.ChatMessage.Prompt
import metisloop.services.model.app.api.processor.PromptTemplateProcessor
import metisloop.shared.lib.lang.ValidationException

/** Handles all message and prompt-related operations */
class ChatRequestBuilder(private val templateProcessor: PromptTemplateProcessor? = null) {

    companion object {
        private const val IMAGE_DATA_PREFIX = "data:image/jpeg;base64,"
        private const val JSON_SCHEMA_REINFORCEMENT =
            "STRICT INSTRUCTION: Follow the system message exactly as given. " +
                "Output must fully comply with its requirements in structure, content, and format, " +
                "with no deviations, omissions, or additions."

        private const val JSON_ONLY_PROMPT =
            """
      IMPORTANT: You must output ONLY valid JSON that exactly matches the provided schema below.
      
      Schema:
      %s
      
      Rules:
      1. Your entire response MUST be valid JSON. Do not include any text, comments, code fences, or formatting outside the JSON object/array.
      2. The JSON MUST strictly conform to the schema's structure, property names, data types, and all constraints.
      3. Do not add, remove, or rename fields beyond what is specified in the schema.
      4. All required fields must be present and valid.
      5. Do not include explanations, extra whitespace outside the JSON, or any other content.
      
      Failure to follow these rules means the output will be rejected.
    """
    }

    fun build(builder: ChatCompletionCreateParams.Builder, chatRequest: ChatGenerationRequest) {
        // Add system message
        val systemMessage = buildSystemMessage(chatRequest)
        if (systemMessage.isNotEmpty()) {
            builder.addSystemMessage(systemMessage)
        }

        // Add all chat messages
        chatRequest.messagesList.forEach { chatMessage -> addMessage(builder, chatMessage) }

        // Add reinforcement message if we have a system message (JSON schema)
        if (chatRequest.hasResponseJsonSchema()) {
            builder.addUserMessage(JSON_SCHEMA_REINFORCEMENT)
        }
    }

    private fun buildSystemMessage(chatRequest: ChatGenerationRequest): String {
        val parts = mutableListOf<String>()

        if (chatRequest.hasSystemMessage()) {
            parts.add(chatRequest.systemMessage)
        }

        if (chatRequest.hasResponseJsonSchema()) {
            val jsonSchemaString = JsonFormat.printer().print(chatRequest.responseJsonSchema)
            parts.add(JSON_ONLY_PROMPT.format(jsonSchemaString).trimIndent())
        }

        return parts.joinToString("\n\n")
    }

    private fun getMessageText(chatMessage: ChatGenerationRequest.ChatMessage): String {
        if (!chatMessage.hasPrompt()) {
            return ""
        }
        val prompt = chatMessage.prompt
        return when (prompt.promptCase) {
            Prompt.PromptCase.PROMPT_TEXT -> prompt.promptText
            Prompt.PromptCase.PROMPT_TEMPLATE -> templateProcessor?.processPrompt(prompt) ?: ""
            Prompt.PromptCase.PROMPT_NOT_SET -> throw ValidationException("Prompt type not set")
            else -> ""
        }
    }

    private fun addMessage(
        builder: ChatCompletionCreateParams.Builder,
        chatMessage: ChatGenerationRequest.ChatMessage,
    ) {
        val messageText = getMessageText(chatMessage)
        when (chatMessage.role) {
            ChatGenerationRequest.ChatMessage.Role.USER -> {
                if (chatMessage.hasImageData()) {
                    val base64Image =
                        Base64.getEncoder().encodeToString(chatMessage.imageData.toByteArray())
                    val imageUrl = IMAGE_DATA_PREFIX + base64Image

                    val textPart =
                        ChatCompletionContentPart.ofText(
                            ChatCompletionContentPartText.builder().text(messageText).build()
                        )
                    val imagePart =
                        ChatCompletionContentPart.ofImageUrl(
                            ChatCompletionContentPartImage.builder()
                                .imageUrl(
                                    ChatCompletionContentPartImage.ImageUrl.builder()
                                        .url(imageUrl)
                                        .build()
                                )
                                .build()
                        )

                    builder.addUserMessageOfArrayOfContentParts(listOf(textPart, imagePart))
                } else {
                    builder.addUserMessage(messageText)
                }
            }
            ChatGenerationRequest.ChatMessage.Role.ASSISTANT -> {
                if (chatMessage.toolCallsCount > 0) {
                    val assistantMessage = ChatCompletionAssistantMessageParam.builder()
                    if (messageText.isNotEmpty()) assistantMessage.content(messageText)

                    chatMessage.toolCallsList.forEach { toolCall ->
                        val argumentsJson =
                            if (toolCall.argumentsCount > 0) {
                                val jsonObject = JsonObject()
                                toolCall.argumentsMap.forEach { (key, value) ->
                                    jsonObject.put(key, value)
                                }
                                jsonObject.encode()
                            } else "{}"

                        assistantMessage.addToolCall(
                            ChatCompletionMessageFunctionToolCall.builder()
                                .id(toolCall.id)
                                .function(
                                    ChatCompletionMessageFunctionToolCall.Function.builder()
                                        .name(toolCall.name)
                                        .arguments(argumentsJson)
                                        .build()
                                )
                                .build()
                        )
                    }
                    builder.addMessage(assistantMessage.build())
                } else {
                    builder.addAssistantMessage(messageText)
                }
            }
            ChatGenerationRequest.ChatMessage.Role.TOOL -> {
                builder.addMessage(
                    ChatCompletionToolMessageParam.builder()
                        .toolCallId(chatMessage.toolCallId)
                        .content(messageText)
                        .build()
                )
            }
            else -> {
                builder.addUserMessage(messageText)
            }
        }
    }
}
