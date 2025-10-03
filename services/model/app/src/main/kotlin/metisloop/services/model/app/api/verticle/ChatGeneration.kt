package metisloop.services.model.app.api.verticle

import com.google.protobuf.InvalidProtocolBufferException
import com.openai.client.OpenAIClient
import com.openai.models.chat.completions.ChatCompletion
import com.openai.models.chat.completions.ChatCompletionCreateParams
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.model.api.ChatGenerationRequest
import metisloop.services.model.api.SubmitGenerationRequest
import metisloop.services.model.api.SubmitGenerationResponse
import metisloop.services.model.api.SubmitGenerationResponseKt
import metisloop.services.model.app.ModelServiceConst
import metisloop.services.model.app.api.ModelCallTracker
import metisloop.services.model.app.api.asProviderName
import metisloop.services.model.app.api.builder.ChatRequestBuilder
import metisloop.services.model.app.api.builder.ChatResponseBuilder
import metisloop.services.model.app.api.builder.ToolRequestBuilder
import metisloop.services.model.app.api.builder.ToolResponseBuilder
import metisloop.services.model.app.api.builder.buildReinforcementMessage
import metisloop.services.model.app.api.builder.toRequestJson
import metisloop.services.model.app.api.builder.toResponseJson
import metisloop.services.model.db.ModelDaoFactory
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.patterns.withRetries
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
    private val modelCallsDao = daoFactory.createModelCallsDao()

    companion object {
        private const val MAX_RETRIES = 3
    }

    override fun resolveAddresses(config: JsonObject) =
        listOf(ModelServiceConst.VerticleAddress.getChatGenerationAddress(provider))

    @MessageHandler
    fun onSubmitChatGeneration(message: Message<SubmitGenerationRequest>) {
        val request = message.body()
        logInfo("Received chat generation request (${request.vendor} / ${request.model})")
        notifySlack("Chat prompt received for ${request.vendor} / ${request.model}", ":brain:")

        require(request.hasChatRequest()) { "Chat request is required for chat generation" }

        val chatRequest = request.chatRequest
        val tracker = ModelCallTracker(modelCallsDao, asProviderName(request.vendor), request.model)

        try {
            val chatCompletion =
                withRetries(
                    maxAttempts = MAX_RETRIES,
                    shouldRetry = { it is InvalidProtocolBufferException },
                    onAttemptFailed = { attempt, error ->
                        logError(
                            "Response parsing failed on attempt $attempt/$MAX_RETRIES for ${request.vendor}/${request.model}",
                            error,
                        )
                    },
                ) { attempt, lastError ->
                    executeChatGeneration(chatRequest, request.model, attempt, lastError, tracker)
                }

            val responses = buildGenerationResponse(chatRequest, chatCompletion)
            tracker.recordSuccess(chatCompletion, chatCompletion.toResponseJson())

            message.reply(
                SubmitGenerationResponse.newBuilder()
                    .setStatus(successStatus())
                    .addAllResponses(responses)
                    .build()
            )
        } catch (e: InvalidProtocolBufferException) {
            tracker.recordFailure("Parsing failed after $MAX_RETRIES attempts: ${e.message}")
            throw e
        } catch (e: Exception) {
            tracker.recordFailure(e.message ?: "Unknown error occurred")
            logError("Chat completion failed for ${request.vendor}/${request.model}", e)
            throw e
        }
    }

    private fun executeChatGeneration(
        chatRequest: ChatGenerationRequest,
        model: String,
        attempt: Int,
        lastError: Exception?,
        tracker: ModelCallTracker,
    ): ChatCompletion {
        val params = buildChatCompletionsRequest(chatRequest, model, attempt, lastError)

        if (attempt == 1) {
            tracker.startTracking(params.toRequestJson())
        }

        val chatCompletion = client.chat().completions().create(params)
        buildGenerationResponse(chatRequest, chatCompletion) // Parse to validate

        return chatCompletion
    }

    private fun buildChatCompletionsRequest(
        chatRequest: ChatGenerationRequest,
        model: String,
        attempt: Int = 1,
        lastError: Exception? = null,
    ): ChatCompletionCreateParams {
        val builder =
            ChatCompletionCreateParams.builder().model(model).apply {
                if (chatRequest.hasMaxTokens()) maxCompletionTokens(chatRequest.maxTokens.toLong())
                if (chatRequest.hasTemperature()) temperature(chatRequest.temperature)
            }

        toolRequestBuilder.build(builder, chatRequest)
        chatRequestBuilder.build(builder, chatRequest)

        // Add reinforcement message on retry attempts
        if (attempt > 1 && lastError != null) {
            builder.addUserMessage(buildReinforcementMessage(lastError))
        }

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
}
