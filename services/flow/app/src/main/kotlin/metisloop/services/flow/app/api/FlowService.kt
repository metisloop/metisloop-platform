package metisloop.services.flow.app.api

import kotlinx.coroutines.flow.Flow
import metisloop.services.flow.api.CancelFlowRunRequest
import metisloop.services.flow.api.CancelFlowRunResponse
import metisloop.services.flow.api.CreateFlowRequest
import metisloop.services.flow.api.CreateFlowResponse
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.flow.api.FlowServiceGrpcKt
import metisloop.services.flow.api.GetFlowRequest
import metisloop.services.flow.api.GetFlowResponse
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
import metisloop.services.flow.api.cancelFlowRunResponse
import metisloop.services.flow.api.createFlowResponse
import metisloop.services.flow.api.getFlowResponse
import metisloop.services.flow.api.getLastFlowRunEventResponse
import metisloop.services.flow.api.listFlowRunsResponse
import metisloop.services.flow.api.listPendingFlowRunInputsResponse
import metisloop.services.flow.api.startFlowRunResponse
import metisloop.services.flow.api.submitFlowRunInputResponse
import metisloop.services.flow.app.FlowConst.VerticleAddress
import metisloop.shared.lib.service.ServiceRouter

class FlowService(val serviceRouter: ServiceRouter) :
    FlowServiceGrpcKt.FlowServiceCoroutineImplBase() {

    override suspend fun createFlow(request: CreateFlowRequest): CreateFlowResponse =
        serviceRouter.request(
            address = VerticleAddress.CREATE_FLOW_ADDRESS,
            request = request,
            onError = { error -> createFlowResponse { this.status = error } },
        )

    override suspend fun getFlow(request: GetFlowRequest): GetFlowResponse =
        serviceRouter.request(
            address = VerticleAddress.GET_FLOW_ADDRESS,
            request = request,
            onError = { error -> getFlowResponse { this.status = error } },
        )

    override suspend fun listFlowRuns(request: ListFlowRunsRequest): ListFlowRunsResponse =
        serviceRouter.request(
            address = VerticleAddress.LIST_FLOW_RUNS_ADDRESS,
            request = request,
            onError = { error -> listFlowRunsResponse { this.status = error } },
        )

    override suspend fun startFlowRun(request: StartFlowRunRequest): StartFlowRunResponse =
        serviceRouter.request(
            address = VerticleAddress.START_FLOW_RUN_ADDRESS,
            request = request,
            onError = { error -> startFlowRunResponse { this.status = error } },
        )

    override suspend fun cancelFlowRun(request: CancelFlowRunRequest): CancelFlowRunResponse =
        serviceRouter.request(
            address = VerticleAddress.CANCEL_FLOW_RUN_ADDRESS,
            request = request,
            onError = { error -> cancelFlowRunResponse { this.status = error } },
        )

    override suspend fun submitFlowRunInput(
        request: SubmitFlowRunInputRequest
    ): SubmitFlowRunInputResponse =
        serviceRouter.request(
            address = VerticleAddress.SUBMIT_FLOW_RUN_INPUT_ADDRESS,
            request = request,
            onError = { error -> submitFlowRunInputResponse { this.status = error } },
        )

    override fun streamFlowRun(request: StreamFlowRunRequest): Flow<FlowRunEvent> =
        serviceRouter.stream(
            targetAddress = VerticleAddress.STREAM_FLOW_EVENTS_ADDRESS,
            request = request,
        )

    override suspend fun getLastFlowRunEvent(
        request: GetLastFlowRunEventRequest
    ): GetLastFlowRunEventResponse =
        serviceRouter.request(
            address = VerticleAddress.GET_LAST_FLOW_RUN_EVENT_ADDRESS,
            request = request,
            onError = { error -> getLastFlowRunEventResponse { this.status = error } },
        )

    override suspend fun listPendingFlowRunInputs(
        request: ListPendingFlowRunInputsRequest
    ): ListPendingFlowRunInputsResponse =
        serviceRouter.request(
            address = VerticleAddress.LIST_PENDING_FLOW_RUN_INPUTS_ADDRESS,
            request = request,
            onError = { error -> listPendingFlowRunInputsResponse { this.status = error } },
        )
}
