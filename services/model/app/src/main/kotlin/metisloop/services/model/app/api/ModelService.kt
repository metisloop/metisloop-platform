package metisloop.services.model.app.api

import io.vertx.core.eventbus.EventBus
import kotlin.time.Duration.Companion.minutes
import metisloop.services.model.api.GenerationType
import metisloop.services.model.api.ModelServiceGrpcKt.ModelServiceCoroutineImplBase
import metisloop.services.model.api.SubmitGenerationRequest
import metisloop.services.model.api.SubmitGenerationResponse
import metisloop.services.model.api.submitGenerationResponse
import metisloop.services.model.app.ModelServiceConst
import metisloop.shared.lib.patterns.serviceSendAndReceive

class ModelService(private val eventBus: EventBus) : ModelServiceCoroutineImplBase() {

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
        return serviceSendAndReceive(
            eventBus,
            address,
            request,
            timeout = 10.minutes,
            onError = { errorStatus -> submitGenerationResponse { status = errorStatus } },
        )
    }

    private suspend fun routeToImageVerticle(
        request: SubmitGenerationRequest
    ): SubmitGenerationResponse {
        val address = ModelServiceConst.VerticleAddress.getImageGenerationAddress(request.vendor)
        return serviceSendAndReceive(
            eventBus,
            address,
            request,
            timeout = 10.minutes,
            onError = { errorStatus -> submitGenerationResponse { status = errorStatus } },
        )
    }
}
