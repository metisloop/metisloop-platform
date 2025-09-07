package metisloop.services.model.api.client

import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import io.vertx.grpc.VertxChannelBuilder
import metisloop.services.model.api.ModelServiceGrpc
import metisloop.services.model.api.SubmitGenerationRequest
import metisloop.services.model.api.SubmitGenerationResponse
import metisloop.services.model.api.tools.ToolRegistry

class ModelServiceClient(vertx: Vertx, config: JsonObject) {

    private val channelConfig: JsonObject = config.getJsonObject("adapter").getJsonObject("model")

    private val channel =
        VertxChannelBuilder.forAddress(
                vertx,
                channelConfig.getString("host"),
                channelConfig.getInteger("port"),
            )
            .usePlaintext()
            .build()

    private val modelService: ModelServiceGrpc.ModelServiceBlockingStub =
        ModelServiceGrpc.newBlockingStub(channel)

    fun submitGeneration(request: SubmitGenerationRequest): SubmitGenerationResponse =
        modelService.submitGeneration(request)

    fun shutdown() {
        channel.shutdown()
    }

    fun chatService(toolRegistry: ToolRegistry = ToolRegistry()) =
        ModelChatService(this, toolRegistry)

    fun imageService() = ModelImageService(this)
}
