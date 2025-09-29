package metisloop.services.model.app.api.verticle

import com.openai.client.OpenAIClient
import com.openai.models.chat.completions.ChatCompletion
import com.openai.models.chat.completions.ChatCompletionCreateParams
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonArray
import io.vertx.core.json.JsonObject
import java.time.Duration
import java.time.OffsetDateTime
import metisloop.services.model.api.ChatGenerationRequest
import metisloop.services.model.api.SubmitGenerationRequest
import metisloop.services.model.api.SubmitGenerationResponse
import metisloop.services.model.api.SubmitGenerationResponseKt
import metisloop.services.model.app.ModelServiceConst
import metisloop.services.model.app.api.asProviderName
import metisloop.services.model.app.api.builder.ChatRequestBuilder
import metisloop.services.model.app.api.builder.ChatResponseBuilder
import metisloop.services.model.app.api.builder.ToolRequestBuilder
import metisloop.services.model.app.api.builder.ToolResponseBuilder
import metisloop.services.model.db.ModelCallsDao
import metisloop.services.model.db.ModelDaoFactory
import metisloop.services.model.db.enums.ModelCallStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ModelProvider

@Suppress("unused")
class ChatGeneration(
    private val provider: ModelProvider,
    private val client: OpenAIClient,
    daoFactory: ModelDaoFactory,
) : BaseVerticle() {

    private val chatRequestBuilder = ChatRequestBuilder()
    private val toolRequestBuilder = ToolRequestBuilder()
    private val chatResponseBuilder = ChatResponseBuilder()
    private val toolResponseBuilder = ToolResponseBuilder()
    private val modelCallsDao: ModelCallsDao = daoFactory.createModelCallsDao()

    override fun resolveAddresses(config: JsonObject) =
        listOf(ModelServiceConst.VerticleAddress.getChatGenerationAddress(provider))

    @MessageHandler
    fun onSubmitChatGeneration(message: Message<SubmitGenerationRequest>) {
        val request = message.body()
        logInfo("Received chat generation request (${request.vendor} / ${request.model})")

        notifySlack("Chat prompt received for ${request.vendor} / ${request.model}", ":brain:")

        require(request.hasChatRequest()) { "Chat request is required for chat generation" }

        val chatRequest = request.chatRequest
        val params = buildChatCompletionsRequest(chatRequest, request.model)

        val startTime = OffsetDateTime.now()
        val requestJson = buildRequestJson(params)

        val modelCallId =
            modelCallsDao.insert(
                startTime = startTime,
                modelProvider = asProviderName(request.vendor),
                modelName = request.model,
                requestPrompt = requestJson.encode(),
                status = ModelCallStatus.success,
            )

        try {
            val chatCompletion = client.chat().completions().create(params)

            val responses = buildGenerationResponse(chatRequest, chatCompletion)

            message.reply(
                SubmitGenerationResponse.newBuilder()
                    .setStatus(successStatus())
                    .addAllResponses(responses)
                    .build()
            )

            val endTime = OffsetDateTime.now()
            val latencyMs = Duration.between(startTime, endTime).toMillis()
            val responseJson = buildResponseJson(chatCompletion)

            val usage = chatCompletion.usage().get()
            modelCallsDao.update(
                id = modelCallId,
                promptTokens = usage.promptTokens().toInt(),
                completionTokens = usage.completionTokens().toInt(),
                totalTokens = usage.totalTokens().toInt(),
                endTime = endTime,
                latencyMs = latencyMs.toInt(),
                responseOutput = responseJson.encode(),
                status = ModelCallStatus.success,
            )
        } catch (e: Exception) {
            val endTime = OffsetDateTime.now()
            val latencyMs = Duration.between(startTime, endTime).toMillis()

            modelCallsDao.update(
                id = modelCallId,
                endTime = endTime,
                latencyMs = latencyMs.toInt(),
                status = ModelCallStatus.failure,
                errorMessage = e.message ?: "Unknown error occurred",
            )

            logError("Chat completion failed for ${request.vendor}/${request.model}", e)
            throw e
        }
    }

    private fun buildChatCompletionsRequest(
        chatRequest: ChatGenerationRequest,
        model: String,
    ): ChatCompletionCreateParams {
        val builder =
            ChatCompletionCreateParams.builder().model(model).apply {
                if (chatRequest.hasMaxTokens()) maxCompletionTokens(chatRequest.maxTokens.toLong())
                if (chatRequest.hasTemperature()) temperature(chatRequest.temperature)
            }

        toolRequestBuilder.build(builder, chatRequest)
        chatRequestBuilder.build(builder, chatRequest)

        return builder.build()
    }

    private fun buildGenerationResponse(
        chatRequest: ChatGenerationRequest,
        chatCompletion: ChatCompletion,
    ) =
        chatCompletion.choices().map { choice ->
            val responseBuilder = SubmitGenerationResponse.ChatResponse.newBuilder()
            chatResponseBuilder.build(
                chatRequest.hasResponseJsonSchema(),
                choice.message(),
                responseBuilder,
            )
            toolResponseBuilder.build(choice.message(), responseBuilder)
            SubmitGenerationResponseKt.generationResponse { chatResponse = responseBuilder.build() }
        }

    private fun buildRequestJson(params: ChatCompletionCreateParams): JsonObject {
        val messages =
            JsonArray().apply {
                params.messages().forEach { message ->
                    add(
                        JsonObject().apply {
                            put(
                                "role",
                                when {
                                    message.isSystem() -> "system"
                                    message.isUser() -> "user"
                                    else -> "unknown"
                                },
                            )
                            put(
                                "content",
                                when {
                                    message.isSystem() ->
                                        message.system().get().content().text().get()
                                    message.isUser() -> message.user().get().content().text().get()
                                    else -> message.toString()
                                },
                            )
                        }
                    )
                }
            }
        return JsonObject().put("messages", messages)
    }

    private fun buildResponseJson(chatCompletion: ChatCompletion): JsonObject {
        val choices =
            JsonArray().apply {
                chatCompletion.choices().forEach { choice ->
                    add(
                        JsonObject()
                            .put("index", choice.index())
                            .put("content", choice.message().content().orElse(""))
                    )
                }
            }
        return JsonObject().put("choices", choices)
    }
}
