package metisloop.services.model.api.client

import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.services.model.api.ModelServiceGrpc
import metisloop.services.model.api.SubmitGenerationRequest
import metisloop.services.model.api.SubmitGenerationResponse
import metisloop.services.model.api.tools.ToolRegistry
import metisloop.shared.proto.client.AppClient

class ModelServiceClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {

    private val channelConfig: JsonObject = config.getJsonObject("services").getJsonObject("model")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private val modelService: ModelServiceGrpc.ModelServiceBlockingStub =
        ModelServiceGrpc.newBlockingStub(channel)

    fun submitGeneration(request: SubmitGenerationRequest): SubmitGenerationResponse =
        modelService.submitGeneration(request)

    fun chatService(toolRegistry: ToolRegistry = ToolRegistry()) =
        ModelChatService(this, toolRegistry)

    fun imageService() = ModelImageService(this)
}
