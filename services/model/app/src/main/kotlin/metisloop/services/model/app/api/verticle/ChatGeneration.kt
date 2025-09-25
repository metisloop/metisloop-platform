package metisloop.services.model.app.api.verticle

import com.openai.client.OpenAIClient
import com.openai.models.chat.completions.ChatCompletion
import com.openai.models.chat.completions.ChatCompletionCreateParams
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.time.OffsetDateTime
import kotlin.jvm.optionals.getOrElse
import metisloop.services.model.api.ChatGenerationRequest
import metisloop.services.model.api.SubmitGenerationRequest
import metisloop.services.model.api.SubmitGenerationResponse
import metisloop.services.model.api.SubmitGenerationResponseKt
import metisloop.services.model.app.ModelServiceConst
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
import metisloop.shared.proto.ModelVendor

@Suppress("unused")
class ChatGeneration(
    private val vendor: ModelVendor,
    private val client: OpenAIClient,
    daoFactory: ModelDaoFactory,
) : BaseVerticle() {

    private val chatRequestBuilder = ChatRequestBuilder()
    private val toolRequestBuilder = ToolRequestBuilder()
    private val chatResponseBuilder = ChatResponseBuilder()
    private val toolResponseBuilder = ToolResponseBuilder()
    private val modelCallsDao: ModelCallsDao = daoFactory.createModelCallsDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(ModelServiceConst.VerticleAddress.getChatGenerationAddress(vendor))
    }

    @MessageHandler
    fun onSubmitChatGeneration(message: Message<SubmitGenerationRequest>) {
        val request = message.body()
        logInfo("Received chat generation request (${request.vendor} / ${request.model})")

        notifySlack("Chat prompt received for ${request.vendor} / ${request.model}", ":brain:")

        require(request.hasChatRequest()) { "Chat request is required for chat generation" }

        val chatRequest = request.chatRequest
        val params = buildChatCompletionsRequest(chatRequest, request.model)

        val startTime = OffsetDateTime.now()
        val requestPrompt = extractRequestPrompt(params)

        // Log the initial request to database
        val modelCallId =
            modelCallsDao.insert(
                startTime = startTime,
                modelVendor = request.vendor.name,
                modelName = request.model,
                requestPrompt = requestPrompt,
                status = ModelCallStatus.success,
            )

        try {
            val chatCompletion = createChatCompletion(params)

            val endTime = OffsetDateTime.now()
            val latencyMs = java.time.Duration.between(startTime, endTime).toMillis().toInt()

            val responseOutput = extractResponseOutput(chatCompletion)

            val usage = chatCompletion.usage().get()

            val promptTokens = usage.promptTokens()
            val completionTokens = usage.completionTokens()
            val totalTokens = usage.totalTokens()

            // Update the database record with successful response
            modelCallsDao.update(
                id = modelCallId,
                promptTokens = promptTokens.toInt(),
                completionTokens = completionTokens.toInt(),
                totalTokens = totalTokens.toInt(),
                endTime = endTime,
                latencyMs = latencyMs,
                responseOutput = responseOutput,
                status = ModelCallStatus.success,
            )

            val responses = buildGenerationResponse(chatRequest, chatCompletion)

            message.reply(
                SubmitGenerationResponse.newBuilder()
                    .setStatus(successStatus())
                    .addAllResponses(responses)
                    .build()
            )
        } catch (e: Exception) {
            val endTime = OffsetDateTime.now()
            val latencyMs = java.time.Duration.between(startTime, endTime).toMillis().toInt()

            // Update the database record with failure information
            modelCallsDao.update(
                id = modelCallId,
                endTime = endTime,
                latencyMs = latencyMs,
                status = ModelCallStatus.failure,
                errorMessage = e.message ?: "Unknown error occurred",
            )

            logError("Chat completion failed for ${request.vendor}/${request.model}", e)
            throw e
        }
    }

    private fun createChatCompletion(params: ChatCompletionCreateParams): ChatCompletion =
        client.chat().completions().create(params)

    private fun buildChatCompletionsRequest(
        chatRequest: ChatGenerationRequest,
        model: String,
    ): ChatCompletionCreateParams {
        val paramsBuilder = ChatCompletionCreateParams.builder().model(model)

        // Apply optional parameters
        chatRequest.apply {
            if (hasMaxTokens()) paramsBuilder.maxCompletionTokens(maxTokens.toLong())
            if (hasTemperature()) paramsBuilder.temperature(temperature)
        }

        // Let each builder handle all their enrichment
        toolRequestBuilder.build(paramsBuilder, chatRequest)
        chatRequestBuilder.build(paramsBuilder, chatRequest)

        return paramsBuilder.build()
    }

    private fun buildGenerationResponse(
        chatRequest: ChatGenerationRequest,
        chatCompletion: ChatCompletion,
    ): List<SubmitGenerationResponse.GenerationResponse> {

        return chatCompletion.choices().map { choice ->
            val message = choice.message()
            val responseBuilder = SubmitGenerationResponse.ChatResponse.newBuilder()

            // Let each builder handle their specific responsibility
            chatResponseBuilder.build(chatRequest.hasResponseJsonSchema(), message, responseBuilder)
            toolResponseBuilder.build(message, responseBuilder)

            SubmitGenerationResponseKt.generationResponse { chatResponse = responseBuilder.build() }
        }
    }

    private fun extractRequestPrompt(params: ChatCompletionCreateParams) =
        params.messages().joinToString("\n\n") { message -> message.toString() }

    private fun extractResponseOutput(chatCompletion: ChatCompletion): String {
        return chatCompletion.choices().joinToString("\n") { choice ->
            choice.message().content().getOrElse { "" }
        }
    }
}
