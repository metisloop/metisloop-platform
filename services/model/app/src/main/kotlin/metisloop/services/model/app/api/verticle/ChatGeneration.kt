package metisloop.services.model.app.api.verticle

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
import metisloop.services.model.app.api.builder.ChatRequestBuilder
import metisloop.services.model.app.api.builder.ChatResponseBuilder
import metisloop.services.model.app.api.builder.ToolRequestBuilder
import metisloop.services.model.app.api.builder.ToolResponseBuilder
import metisloop.services.model.app.api.processor.PromptTemplateProcessor
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ModelVendor

@Suppress("unused")
class ChatGeneration(
    private val vendor: ModelVendor,
    private val client: OpenAIClient,
    private val templateProcessor: PromptTemplateProcessor? = null,
) : BaseVerticle() {

    private val chatRequestBuilder = ChatRequestBuilder(templateProcessor)
    private val toolRequestBuilder = ToolRequestBuilder()
    private val chatResponseBuilder = ChatResponseBuilder()
    private val toolResponseBuilder = ToolResponseBuilder()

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

        val chatCompletion = createChatCompletion(params)

        val responses = buildGenerationResponse(chatRequest, chatCompletion)

        message.reply(
            SubmitGenerationResponse.newBuilder()
                .setStatus(successStatus())
                .addAllResponses(responses)
                .build()
        )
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
}
