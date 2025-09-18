package metisloop.services.flow.app.api

import io.vertx.core.eventbus.EventBus
import kotlinx.coroutines.flow.Flow
import metisloop.services.flow.api.CancelFlowRunRequest
import metisloop.services.flow.api.CancelFlowRunResponse
import metisloop.services.flow.api.CreateFlowRequest
import metisloop.services.flow.api.CreateFlowResponse
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.flow.api.FlowServiceGrpcKt
import metisloop.services.flow.api.GetFlowRequest
import metisloop.services.flow.api.GetFlowResponse
import metisloop.services.flow.api.ListFlowRunsRequest
import metisloop.services.flow.api.ListFlowRunsResponse
import metisloop.services.flow.api.StartFlowRunRequest
import metisloop.services.flow.api.StartFlowRunResponse
import metisloop.services.flow.api.StreamFlowRunRequest
import metisloop.services.flow.api.SubmitFlowRunInputRequest
import metisloop.services.flow.api.SubmitFlowRunInputResponse
import metisloop.services.flow.api.cancelFlowRunResponse
import metisloop.services.flow.api.createFlowResponse
import metisloop.services.flow.api.getFlowResponse
import metisloop.services.flow.api.listFlowRunsResponse
import metisloop.services.flow.api.startFlowRunResponse
import metisloop.services.flow.api.submitFlowRunInputResponse
import metisloop.services.flow.app.FlowConst.VerticleAddress
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.patterns.serviceSendAndReceive
import metisloop.shared.lib.patterns.serviceStreamSafely

class FlowService(val eventBus: EventBus) : FlowServiceGrpcKt.FlowServiceCoroutineImplBase() {

    override suspend fun createFlow(request: CreateFlowRequest): CreateFlowResponse =
        serviceSendAndReceive(
            eventBus,
            VerticleAddress.CREATE_FLOW_ADDRESS,
            request,
            onError = { _ -> createFlowResponse { this.status = internalErrorStatus() } },
        )

    override suspend fun getFlow(request: GetFlowRequest): GetFlowResponse =
        serviceSendAndReceive(
            eventBus,
            VerticleAddress.GET_FLOW_ADDRESS,
            request,
            onError = { _ -> getFlowResponse { this.status = internalErrorStatus() } },
        )

    override suspend fun listFlowRuns(request: ListFlowRunsRequest): ListFlowRunsResponse =
        serviceSendAndReceive(
            eventBus,
            VerticleAddress.LIST_FLOW_RUNS_ADDRESS,
            request,
            onError = { _ -> listFlowRunsResponse { this.status = internalErrorStatus() } },
        )

    override suspend fun startFlowRun(request: StartFlowRunRequest): StartFlowRunResponse =
        serviceSendAndReceive(
            eventBus,
            VerticleAddress.START_FLOW_RUN_ADDRESS,
            request,
            onError = { _ -> startFlowRunResponse { this.status = internalErrorStatus() } },
        )

    override suspend fun cancelFlowRun(request: CancelFlowRunRequest): CancelFlowRunResponse =
        serviceSendAndReceive(
            eventBus,
            VerticleAddress.CANCEL_FLOW_RUN_ADDRESS,
            request,
            onError = { _ -> cancelFlowRunResponse { this.status = internalErrorStatus() } },
        )

    override suspend fun submitFlowRunInput(
        request: SubmitFlowRunInputRequest
    ): SubmitFlowRunInputResponse =
        serviceSendAndReceive(
            eventBus,
            VerticleAddress.SUBMIT_FLOW_RUN_INPUT_ADDRESS,
            request,
            onError = { _ -> submitFlowRunInputResponse { this.status = internalErrorStatus() } },
        )

    override fun streamFlowRun(request: StreamFlowRunRequest): Flow<FlowRunEvent> =
        serviceStreamSafely(
            eventBus,
            targetAddress = VerticleAddress.STREAM_FLOW_EVENTS_ADDRESS,
            request = request,
        )
}
