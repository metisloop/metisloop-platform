package metisloop.services.browseruse.api.client

import io.grpc.CompressorRegistry
import io.grpc.DecompressorRegistry
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import io.vertx.grpc.VertxChannelBuilder
import metisloop.services.browseruse.api.AgentServiceGrpc
import metisloop.services.browseruse.api.CreateAgentRequest
import metisloop.services.browseruse.api.CreateAgentResponse
import metisloop.services.browseruse.api.RunAgentRequest
import metisloop.services.browseruse.api.RunAgentResponse
import metisloop.services.browseruse.api.StopAgentRequest
import metisloop.services.browseruse.api.StopAgentResponse

class BrowserUseServiceClient(vertx: Vertx, config: JsonObject) {
    private val channelConfig: JsonObject =
        config.getJsonObject("adapter").getJsonObject("browseruse")

    private val channel =
        VertxChannelBuilder.forAddress(
                vertx,
                channelConfig.getString("host"),
                channelConfig.getInteger("port"),
            )
            .usePlaintext()
            .compressorRegistry(CompressorRegistry.getDefaultInstance())
            .decompressorRegistry(DecompressorRegistry.getDefaultInstance())
            .build()

    private val agent: AgentServiceGrpc.AgentServiceBlockingStub =
        AgentServiceGrpc.newBlockingStub(channel)

    fun createAgent(request: CreateAgentRequest): CreateAgentResponse = agent.createAgent(request)

    fun runAgent(request: RunAgentRequest): RunAgentResponse = agent.runAgent(request)

    fun stopAgent(request: StopAgentRequest): StopAgentResponse = agent.stopAgent(request)

    fun shutdown() {
        channel.shutdown()
    }

    fun service() = BrowserUseService(this)
}
