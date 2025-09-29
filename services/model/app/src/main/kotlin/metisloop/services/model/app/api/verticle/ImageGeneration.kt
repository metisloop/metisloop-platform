package metisloop.services.model.app.api.verticle

import com.google.protobuf.ByteString
import com.openai.client.OpenAIClient
import com.openai.models.ChatModel
import com.openai.models.responses.Response
import com.openai.models.responses.ResponseCreateParams
import com.openai.models.responses.ResponseInputImage
import com.openai.models.responses.ResponseInputItem
import com.openai.models.responses.ResponseOutputItem
import com.openai.models.responses.Tool
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.util.Base64
import kotlin.jvm.optionals.getOrNull
import metisloop.services.model.api.ImageGenerationRequest
import metisloop.services.model.api.SubmitGenerationRequest
import metisloop.services.model.api.SubmitGenerationResponse
import metisloop.services.model.api.SubmitGenerationResponseKt
import metisloop.services.model.app.ModelServiceConst
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ModelProvider

@Suppress("unused")
class ImageGeneration(private val provider: ModelProvider, private val client: OpenAIClient) :
    BaseVerticle() {

    companion object {
        private const val IMAGE_DATA_PREFIX = "data:image/jpeg;base64,"
    }

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(ModelServiceConst.VerticleAddress.getImageGenerationAddress(provider))
    }

    @MessageHandler
    fun onSubmitImageGeneration(message: Message<SubmitGenerationRequest>) {
        val request = message.body()
        logInfo(
            "Received image generation request for provider: ${request.vendor}, model: ${request.model}"
        )

        require(request.hasImageRequest()) { "Image request is required for image generation" }

        try {
            val inputItems = buildInputItems(request)
            val createParams = buildResponseCreateParams(request, inputItems)
            val sdkResponse = client.responses().create(createParams)

            validateResponse(sdkResponse)

            val responses = processOutputs(sdkResponse)

            message.reply(
                SubmitGenerationResponse.newBuilder()
                    .setStatus(successStatus())
                    .addAllResponses(responses)
                    .build()
            )
        } catch (e: Exception) {
            logError("Error processing image generation request", e)
            message.fail(500, e.message)
        }
    }

    private fun buildInputItems(request: SubmitGenerationRequest): List<ResponseInputItem> =
        buildList {
            val imageRequest = request.imageRequest

            // Create user message with the image generation prompt
            val messageBuilder =
                ResponseInputItem.Message.builder()
                    .role(ResponseInputItem.Message.Role.Companion.USER)
                    .addInputTextContent(imageRequest.prompt)

            // Add input image if provided for image-to-image generation
            if (imageRequest.hasInputImageData()) {
                val base64Image =
                    Base64.getEncoder().encodeToString(imageRequest.inputImageData.toByteArray())
                val imageUrl = IMAGE_DATA_PREFIX + base64Image

                val imageInput =
                    ResponseInputImage.Companion.builder()
                        .detail(ResponseInputImage.Detail.AUTO)
                        .imageUrl(imageUrl)
                        .build()

                messageBuilder.addContent(imageInput)
            }

            add(ResponseInputItem.Companion.ofMessage(messageBuilder.build()))
        }

    private fun buildResponseCreateParams(
        request: SubmitGenerationRequest,
        inputItems: List<ResponseInputItem>,
    ): ResponseCreateParams {
        val builder =
            ResponseCreateParams.Companion.builder()
                .store(false)
                .inputOfResponse(inputItems)
                .model(ChatModel.Companion.of(request.model))
                .addTool(createImageGenerationTool(request.imageRequest))

        return builder.build()
    }

    private fun createImageGenerationTool(imageRequest: ImageGenerationRequest): Tool {
        val imageGeneration =
            Tool.ImageGeneration.builder()
                .background(Tool.ImageGeneration.Background.AUTO)
                .inputFidelity(Tool.ImageGeneration.InputFidelity.HIGH)
                .model(Tool.ImageGeneration.Model.GPT_IMAGE_1)
                .moderation(Tool.ImageGeneration.Moderation.AUTO)
                .outputCompression(100L)
                .outputFormat(Tool.ImageGeneration.OutputFormat.PNG)
                .partialImages(0L)

        // Set quality - use HIGH as default
        imageGeneration.quality(Tool.ImageGeneration.Quality.HIGH)

        // Set size - use 1536x1024 as used in the original
        imageGeneration.size(Tool.ImageGeneration.Size._1536X1024)

        // Style is not supported in this SDK version

        return Tool.Companion.ofImageGeneration(imageGeneration.build())
    }

    private fun validateResponse(sdkResponse: Response) {
        require(sdkResponse.output().isNotEmpty()) {
            "Empty output for request ID: ${sdkResponse.id()}"
        }
    }

    private fun processOutputs(
        sdkResponse: Response
    ): List<SubmitGenerationResponse.GenerationResponse> {
        return sdkResponse.output().flatMap { output ->
            when {
                output.isImageGenerationCall() -> processImageOutput(output, sdkResponse.id())
                else -> {
                    logWarn("Unexpected output type: $output for request ID: ${sdkResponse.id()}")
                    emptyList()
                }
            }
        }
    }

    private fun processImageOutput(
        output: ResponseOutputItem,
        requestId: String,
    ): List<SubmitGenerationResponse.GenerationResponse> {
        val imageGeneration =
            output.imageGenerationCall().getOrNull()
                ?: throw IllegalStateException(
                    "Expected image generation call, got null for request ID: $requestId"
                )

        val bytes = Base64.getDecoder().decode(imageGeneration.result().get())

        return listOf(
            SubmitGenerationResponseKt.generationResponse {
                imageResponse =
                    SubmitGenerationResponse.ImageResponse.newBuilder()
                        .setImageData(ByteString.copyFrom(bytes))
                        .build()
            }
        )
    }
}
