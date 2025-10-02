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
import metisloop.services.flow.api.GetLastFlowRunEventRequest
import metisloop.services.flow.api.GetLastFlowRunEventResponse
import metisloop.services.flow.api.ListFlowRunsRequest
import metisloop.services.flow.api.ListFlowRunsResponse
import metisloop.services.flow.api.ListPendingFlowRunInputsRequest
import metisloop.services.flow.api.ListPendingFlowRunInputsResponse
import metisloop.services.flow.api.StartFlowRunRequest
import metisloop.services.flow.api.StartFlowRunResponse
import metisloop.services.flow.api.StreamFlowRunRequest
import metisloop.services.flow.api.SubmitFlowRunInputRequest
import metisloop.services.flow.api.SubmitFlowRunInputResponse
import metisloop.shared.lib.app.AppClient

class FlowServiceClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject = config.getJsonObject("services").getJsonObject("flow")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private val flowService: FlowServiceGrpc.FlowServiceBlockingStub =
        FlowServiceGrpc.newBlockingStub(channel)

    private val flowStreamService: FlowServiceGrpc.FlowServiceStub =
        FlowServiceGrpc.newStub(channel)

    fun streamFlowRun(request: StreamFlowRunRequest, streamObserver: StreamObserver<FlowRunEvent>) =
        withBlockingRetry {
            flowStreamService.streamFlowRun(request, streamObserver)
        }

    fun createFlow(request: CreateFlowRequest): CreateFlowResponse = withBlockingRetry {
        flowService.createFlow(request)
    }

    fun startFlowRun(request: StartFlowRunRequest): StartFlowRunResponse = withBlockingRetry {
        flowService.startFlowRun(request)
    }

    fun cancelFlowRun(request: CancelFlowRunRequest): CancelFlowRunResponse = withBlockingRetry {
        flowService.cancelFlowRun(request)
    }

    fun submitFlowRunInput(request: SubmitFlowRunInputRequest): SubmitFlowRunInputResponse =
        withBlockingRetry {
            flowService.submitFlowRunInput(request)
        }

    fun listFlowRuns(request: ListFlowRunsRequest): ListFlowRunsResponse = withBlockingRetry {
        flowService.listFlowRuns(request)
    }

    fun getLastFlowRunEvent(request: GetLastFlowRunEventRequest): GetLastFlowRunEventResponse =
        withBlockingRetry {
            flowService.getLastFlowRunEvent(request)
        }

    fun listPendingFlowRunInputs(
        request: ListPendingFlowRunInputsRequest
    ): ListPendingFlowRunInputsResponse = withBlockingRetry {
        flowService.listPendingFlowRunInputs(request)
    }

    fun service() = FlowService(this)
}
