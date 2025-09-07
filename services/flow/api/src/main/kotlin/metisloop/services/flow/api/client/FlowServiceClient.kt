package metisloop.services.flow.api.client

import io.grpc.stub.StreamObserver
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.CancelFlowRunRequest
import metisloop.services.flow.api.CancelFlowRunResponse
import metisloop.services.flow.api.CreateFlowRequest
import metisloop.services.flow.api.CreateFlowResponse
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.flow.api.FlowServiceGrpc
import metisloop.services.flow.api.StartFlowRunRequest
import metisloop.services.flow.api.StartFlowRunResponse
import metisloop.services.flow.api.StreamFlowRunRequest
import metisloop.services.flow.api.SubmitFlowRunInputRequest
import metisloop.services.flow.api.SubmitFlowRunInputResponse
import metisloop.shared.proto.client.AppClient

class FlowServiceClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject =
        config.getJsonObject("workflow").getJsonObject("service")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private val executionService: FlowServiceGrpc.FlowServiceBlockingStub =
        FlowServiceGrpc.newBlockingStub(channel)

    private val executionStreamService: FlowServiceGrpc.FlowServiceStub =
        FlowServiceGrpc.newStub(channel)

    fun streamFlowRun(request: StreamFlowRunRequest, streamObserver: StreamObserver<FlowRunEvent>) =
        executionStreamService.streamFlowRun(request, streamObserver)

    fun createFlow(request: CreateFlowRequest): CreateFlowResponse =
        executionService.createFlow(request)

    fun startFlowRun(request: StartFlowRunRequest): StartFlowRunResponse =
        executionService.startFlowRun(request)

    fun cancelFlowRun(request: CancelFlowRunRequest): CancelFlowRunResponse =
        executionService.cancelFlowRun(request)

    fun submitFlowRunInput(request: SubmitFlowRunInputRequest): SubmitFlowRunInputResponse =
        executionService.submitFlowRunInput(request)

    fun service() = FlowService(this)
}
