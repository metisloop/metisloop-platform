package metisloop.services.flow.app

import io.vertx.core.eventbus.EventBus
import kotlinx.coroutines.flow.Flow
import metisloop.services.flow.FlowConst.VerticleAddress
import metisloop.services.flow.api.CancelFlowRunRequest
import metisloop.services.flow.api.CancelFlowRunResponse
import metisloop.services.flow.api.CreateFlowRequest
import metisloop.services.flow.api.CreateFlowResponse
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.flow.api.FlowServiceGrpcKt
import metisloop.services.flow.api.StartFlowRunRequest
import metisloop.services.flow.api.StartFlowRunResponse
import metisloop.services.flow.api.StreamFlowRunRequest
import metisloop.services.flow.api.SubmitFlowRunInputRequest
import metisloop.services.flow.api.SubmitFlowRunInputResponse
import metisloop.services.flow.api.cancelFlowRunResponse
import metisloop.services.flow.api.createFlowResponse
import metisloop.services.flow.api.startFlowRunResponse
import metisloop.services.flow.api.submitFlowRunInputResponse
import metisloop.services.flow.command.streamWorkflowCommand
import metisloop.shared.lib.patterns.sendAndReceiveSafely
import metisloop.shared.lib.patterns.streamSafely
import metisloop.shared.proto.ext.internalErrorStatus

class FlowService(val eventBus: EventBus) : FlowServiceGrpcKt.FlowServiceCoroutineImplBase() {

    private val workflowCommandAddress = VerticleAddress.WORKFLOW_COMMAND_ADDRESS
    private val workflowEventAddress = VerticleAddress.WORKFLOW_EVENTS_ADDRESS

    override suspend fun createFlow(request: CreateFlowRequest): CreateFlowResponse =
        sendAndReceiveSafely(
            eventBus,
            workflowCommandAddress,
            request,
            onError = { _ -> createFlowResponse { this.status = internalErrorStatus() } },
        )

    override suspend fun startFlowRun(request: StartFlowRunRequest): StartFlowRunResponse =
        sendAndReceiveSafely(
            eventBus,
            workflowCommandAddress,
            request,
            onError = { _ -> startFlowRunResponse { this.status = internalErrorStatus() } },
        )

    override suspend fun cancelFlowRun(request: CancelFlowRunRequest): CancelFlowRunResponse =
        sendAndReceiveSafely(
            eventBus,
            workflowCommandAddress,
            request,
            onError = { _ -> cancelFlowRunResponse { this.status = internalErrorStatus() } },
        )

    override suspend fun submitFlowRunInput(
        request: SubmitFlowRunInputRequest
    ): SubmitFlowRunInputResponse =
        sendAndReceiveSafely(
            eventBus,
            workflowCommandAddress,
            request,
            onError = { _ -> submitFlowRunInputResponse { this.status = internalErrorStatus() } },
        )

    override fun streamFlowRun(request: StreamFlowRunRequest): Flow<FlowRunEvent> =
        streamSafely(
            eventBus,
            targetAddress = workflowEventAddress,
            streamAddress = streamAddress(request.runId),
            request = streamWorkflow(request.runId, streamAddress(request.runId)),
        )

    fun streamWorkflow(runId: String, streamAddress: String) = streamWorkflowCommand {
        this.runId = runId
        this.streamAddress = streamAddress
    }

    fun streamAddress(runId: String) = "${VerticleAddress.WORKFLOW_EVENTS_ADDRESS}.$runId"
}
