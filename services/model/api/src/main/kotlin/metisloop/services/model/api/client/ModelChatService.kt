package metisloop.services.model.api.client

import com.fasterxml.jackson.databind.JsonMappingException
import com.google.protobuf.Struct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import metisloop.services.model.api.ChatGenerationRequest
import metisloop.services.model.api.ChatGenerationRequest.*
import metisloop.services.model.api.ChatGenerationRequestKt.chatMessage
import metisloop.services.model.api.GenerationType
import metisloop.services.model.api.SubmitGenerationRequest
import metisloop.services.model.api.SubmitGenerationResponse
import metisloop.services.model.api.ToolCall
import metisloop.services.model.api.tools.ToolRegistry
import metisloop.shared.lib.ModelNames
import metisloop.shared.lib.ext.isStringType
import metisloop.shared.lib.ext.requireSuccess
import metisloop.shared.lib.ext.toByteString
import metisloop.shared.lib.ext.toJsonSchema
import metisloop.shared.lib.ext.toStruct
import metisloop.shared.lib.ext.toType
import metisloop.shared.proto.ModelVendor
import org.slf4j.Logger
import org.slf4j.LoggerFactory

@Suppress("FunctionName")
class ModelChatService(
    val client: ModelServiceClient,
    val toolRegistry: ToolRegistry = ToolRegistry(),
    val defaultOptions: ChatOptions = ChatOptions(),
) {
    val logger: Logger = LoggerFactory.getLogger(this::class.java)

    inline fun <reified T : Any> runChatRequest(
        messages: List<ChatMessage>,
        options: ChatOptions = defaultOptions,
    ): T {

        val jsonSchema = if (!isStringType<T>()) toJsonSchema(T::class).toStruct() else null
        var attempt = 0
        var conversationMessages = messages.toMutableList()
        while (true) {
            val chatRequest = _buildChatRequest(conversationMessages, options, jsonSchema)

            val response =
                client.submitGeneration(
                    SubmitGenerationRequest.newBuilder()
                        .setVendor(options.modelVendor)
                        .setModel(options.modelName)
                        .setGenerationType(GenerationType.CHAT)
                        .setChatRequest(chatRequest)
                        .build()
                )

            response.status.requireSuccess("Failed to submit generation request")
            require(response.responsesList.isNotEmpty()) {
                "No responses received from model adapter"
            }

            val chatResponse = _extractChatResponse(response)

            when {
                chatResponse.toolCallsList.isNotEmpty() -> {
                    _handleToolCalls(chatResponse, conversationMessages)
                }

                chatResponse.hasJsonResponse() -> {
                    try {
                        return chatResponse.jsonResponse.toType(T::class)
                    } catch (e: JsonMappingException) {
                        attempt++
                        if (attempt <= options.maxRetries) {
                            logger.warn(
                                "JSON deserialization failed on attempt $attempt/${options.maxRetries}. Retrying... Error: ${e.message}"
                            )
                            conversationMessages =
                                messages.toMutableList() // reset the conversation messages
                            continue
                        } else {
                            logger.error(
                                "JSON deserialization failed after ${options.maxRetries} attempts. Giving up."
                            )
                            throw e
                        }
                    }
                }

                chatResponse.hasTextResponse() -> {
                    if (isStringType<T>()) {
                        return chatResponse.textResponse as T
                    }
                    conversationMessages.add(
                        textMessage(chatResponse.textResponse, ChatMessage.Role.ASSISTANT)
                    )
                }

                else -> error("Chat response has no content")
            }
        }
    }

    fun _buildChatRequest(
        conversationMessages: List<ChatMessage>,
        options: ChatOptions,
        jsonSchema: Struct?,
    ): ChatGenerationRequest =
        newBuilder()
            .apply {
                addAllMessages(conversationMessages)
                addAllTools(toolRegistry.tools())
                jsonSchema?.let { setResponseJsonSchema(jsonSchema) }
                options.systemMessage?.let { setSystemMessage(it) }
                options.maxTokens?.let { setMaxTokens(it) }
                options.temperature?.let { setTemperature(it) }
            }
            .build()

    fun _extractChatResponse(
        response: SubmitGenerationResponse
    ): SubmitGenerationResponse.ChatResponse {
        val chatResponses = response.responsesList.filter { it.hasChatResponse() }
        require(chatResponses.size == 1) {
            "Expected exactly one chat response, but received ${chatResponses.size}"
        }
        return chatResponses.first().chatResponse
    }

    fun _handleToolCalls(
        chatResponse: SubmitGenerationResponse.ChatResponse,
        conversationMessages: MutableList<ChatMessage>,
    ) {
        val content = if (chatResponse.hasTextResponse()) chatResponse.textResponse else null
        conversationMessages.add(toolCallMessage(chatResponse.toolCallsList, content))

        for (toolCall in chatResponse.toolCallsList) {
            val toolResult =
                runBlocking(Dispatchers.IO) {
                    logger.info("Calling tool $toolCall")
                    toolRegistry.executeTool(toolCall)
                }
            conversationMessages.add(toolResponseMessage(toolCall.id, toolResult))
        }
    }

    data class ChatOptions(
        val modelVendor: ModelVendor = ModelVendor.MODEL_VENDOR_GROQ,
        val modelName: String = ModelNames.Groq.Chat.LLAMA_4_MAVERICK,
        val systemMessage: String? = null,
        val maxTokens: Int? = null,
        val temperature: Double? = null,
        val maxRetries: Int = 5,
    )

    private fun toolCallMessage(toolCalls: List<ToolCall>, text: String? = null) = chatMessage {
        this.role = ChatMessage.Role.ASSISTANT
        text?.let { this.prompt = ChatMessage.Prompt.newBuilder().setPromptText(it).build() }
        this.toolCalls.addAll(toolCalls)
    }

    private fun toolResponseMessage(toolCallId: String, text: String) = chatMessage {
        this.role = ChatMessage.Role.TOOL
        this.prompt = ChatMessage.Prompt.newBuilder().setPromptText(text).build()
        this.toolCallId = toolCallId
    }
}

fun singleTextMessage(prompt: String, role: ChatMessage.Role = ChatMessage.Role.USER) =
    listOf(textMessage(prompt, role))

fun singleTemplateMessage(
    templateName: String,
    parameters: Map<String, String>,
    role: ChatMessage.Role = ChatMessage.Role.USER,
) = listOf(templateMessage(templateName, parameters, role))

fun singleMixedMessage(
    text: String,
    imageData: ByteArray,
    role: ChatMessage.Role = ChatMessage.Role.USER,
) =
    listOf(
        chatMessage {
            this.prompt = ChatMessage.Prompt.newBuilder().setPromptText(text).build()
            this.imageData = imageData.toByteString()
            this.role = role
        }
    )

fun textMessage(text: String, role: ChatMessage.Role = ChatMessage.Role.USER) = chatMessage {
    this.prompt = ChatMessage.Prompt.newBuilder().setPromptText(text).build()
    this.role = role
}

fun templateMessage(
    templateName: String,
    parameters: Map<String, String>,
    role: ChatMessage.Role = ChatMessage.Role.USER,
) = chatMessage {
    this.prompt =
        ChatMessage.Prompt.newBuilder()
            .setPromptTemplate(
                ChatMessage.Prompt.PromptTemplate.newBuilder()
                    .setTemplateName(templateName)
                    .putAllPromptParameters(parameters)
                    .build()
            )
            .build()
    this.role = role
}

fun mixedMessage(
    text: String,
    imageData: ByteArray,
    role: ChatMessage.Role = ChatMessage.Role.USER,
): ChatMessage = chatMessage {
    this.prompt = ChatMessage.Prompt.newBuilder().setPromptText(text).build()
    this.imageData = imageData.toByteString()
    this.role = role
}
