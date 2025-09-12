package metisloop.services.model.app.api.client

import metisloop.services.model.app.api.GenerationType
import metisloop.services.model.app.api.ImageGenerationRequest
import metisloop.services.model.app.api.SubmitGenerationRequest
import metisloop.shared.lib.ModelConstants
import metisloop.shared.lib.ext.toByteString
import metisloop.shared.proto.ModelVendor
import metisloop.shared.proto.ext.requireSuccess

class ModelImageService(private val client: ModelServiceClient) {

    fun submitImageGenerationRequest(
        inputs: ImageInputs,
        vendor: ModelVendor = ModelVendor.MODEL_VENDOR_OPENAI,
        model: String = ModelConstants.OpenAI.Image.GPT_4O,
        options: ImageOptions = ImageOptions(),
    ): ByteArray {
        val request =
            SubmitGenerationRequest.newBuilder()
                .setVendor(vendor)
                .setModel(model)
                .apply {
                    setGenerationType(GenerationType.IMAGE)
                    setImageRequest(
                        ImageGenerationRequest.newBuilder()
                            .apply {
                                setPrompt(inputs.prompt)
                                options.size?.let(::setSize)
                                options.quality?.let(::setQuality)
                                options.style?.let(::setStyle)
                                inputs.inputImageData?.let { setInputImageData(it.toByteString()) }
                            }
                            .build()
                    )
                }
                .build()

        val response = client.submitGeneration(request)
        response.status.requireSuccess("Failed to submit image generation request")

        require(response.responsesList.isNotEmpty()) {
            "No responses received from image model adapter"
        }

        val imageResponses = response.responsesList.filter { it.hasImageResponse() }
        require(imageResponses.size == 1) {
            "Expected exactly one image response, but received ${imageResponses.size}"
        }

        return imageResponses.first().imageResponse.imageData.toByteArray()
    }
}

data class ImageOptions(
    val size: String? = null,
    val quality: String? = null,
    val style: String? = null,
)

data class ImageInputs(val prompt: String, val inputImageData: ByteArray? = null)
