package metisloop.services.browseragent.api.client

import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.services.browseragent.api.AgentEvent
import metisloop.services.browseragent.api.AgentServiceGrpc
import metisloop.services.browseragent.api.RunAgentRequest
import metisloop.services.browseragent.api.StartAgentRequest
import metisloop.services.browseragent.api.StartAgentResponse
import metisloop.services.browseragent.api.StopAgentRequest
import metisloop.services.browseragent.api.StopAgentResponse
import metisloop.shared.lib.app.AppClient

class BrowserAgentServiceClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject =
        config.getJsonObject("services").getJsonObject("browseragent")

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

    fun service() = BrowserAgentService(this)
}
