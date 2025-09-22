package metisloop.services.browseruse.api.client

import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.services.browseruse.api.AgentEvent
import metisloop.services.browseruse.api.AgentServiceGrpc
import metisloop.services.browseruse.api.RunAgentRequest
import metisloop.services.browseruse.api.StartAgentRequest
import metisloop.services.browseruse.api.StartAgentResponse
import metisloop.services.browseruse.api.StopAgentRequest
import metisloop.services.browseruse.api.StopAgentResponse
import metisloop.shared.lib.app.AppClient

class BrowserUseServiceClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject =
        config.getJsonObject("services").getJsonObject("browser_use")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))
    private val blockingAgent: AgentServiceGrpc.AgentServiceBlockingStub =
        AgentServiceGrpc.newBlockingStub(channel)
    private val streamingAgent: AgentServiceGrpc.AgentServiceBlockingStub =
        AgentServiceGrpc.newBlockingStub(channel)

    fun startAgent(request: StartAgentRequest): StartAgentResponse = withBlockingRetry {
        blockingAgent.startAgent(request)
    }

    fun streamRunAgent(request: RunAgentRequest): Iterator<AgentEvent> =
        streamingAgent.streamRunAgent(request)

    fun stopAgent(request: StopAgentRequest): StopAgentResponse = withBlockingRetry {
        blockingAgent.stopAgent(request)
    }

    fun service() = BrowserUseService(this)
}
