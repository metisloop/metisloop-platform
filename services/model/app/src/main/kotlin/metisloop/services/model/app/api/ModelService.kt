package metisloop.services.model.app.api

import kotlin.time.Duration.Companion.minutes
import metisloop.services.model.api.GenerationType
import metisloop.services.model.api.ModelServiceGrpcKt.ModelServiceCoroutineImplBase
import metisloop.services.model.api.SubmitGenerationRequest
import metisloop.services.model.api.SubmitGenerationResponse
import metisloop.services.model.api.submitGenerationResponse
import metisloop.services.model.app.ModelServiceConst
import metisloop.shared.lib.service.ServiceRouter

class ModelService(private val serviceRouter: ServiceRouter) : ModelServiceCoroutineImplBase() {

    override suspend fun submitGeneration(
        request: SubmitGenerationRequest
    ): SubmitGenerationResponse {
        return when (request.generationType) {
            GenerationType.CHAT -> routeToChatVerticle(request)
            GenerationType.IMAGE -> routeToImageVerticle(request)
            else ->
                throw IllegalArgumentException(
                    "Unsupported generation type: ${request.generationType}"
                )
        }
    }

    private suspend fun routeToChatVerticle(
        request: SubmitGenerationRequest
    ): SubmitGenerationResponse {
        val address = ModelServiceConst.VerticleAddress.getChatGenerationAddress(request.vendor)
        return serviceRouter.request(
            address = address,
            request = request,
            timeout = 10.minutes,
            onError = { errorStatus -> submitGenerationResponse { status = errorStatus } },
        )
    }

    private suspend fun routeToImageVerticle(
        request: SubmitGenerationRequest
    ): SubmitGenerationResponse {
        val address = ModelServiceConst.VerticleAddress.getImageGenerationAddress(request.vendor)
        return serviceRouter.request(
            address = address,
            request = request,
            timeout = 10.minutes,
            onError = { errorStatus -> submitGenerationResponse { status = errorStatus } },
        )
    }
}
