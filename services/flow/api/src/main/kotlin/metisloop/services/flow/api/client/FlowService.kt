package metisloop.services.flow.api.client

import com.google.protobuf.Message
import io.grpc.stub.StreamObserver
import metisloop.services.flow.api.FlowRun
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.flow.api.ListFlowRunsRequestKt.flowRunsFilter
import metisloop.services.flow.api.createFlowRequest
import metisloop.services.flow.api.listFlowRunsRequest
import metisloop.services.flow.api.startFlowRunRequest
import metisloop.services.flow.api.streamFlowRunRequest
import metisloop.services.flow.api.submitFlowRunInputRequest
import metisloop.shared.proto.ext.isSuccess
import metisloop.shared.proto.ext.pack

class FlowService(val client: FlowServiceClient) {

    fun createAndRunFlow(
        flowName: String,
        input: Message,
        observer: StreamObserver<FlowRunEvent>,
    ): String {
        val workflowId = createFlow(flowName, input)
        val runId = runFlow(workflowId)
        streamFlow(runId, observer)
        return runId
    }

    fun fetchFlowRunsByFlowId(flowId: String): List<FlowRun> {
        val response =
            client.listFlowRuns(
                listFlowRunsRequest { this.filter = flowRunsFilter { this.flowId = flowId } }
            )
        require(response.status.isSuccess(), { "Error listing flow runs for flow id : $flowId" })
        return response.flowRunList
    }

    fun createFlow(flowName: String, input: Message): String {
        val response =
            client.createFlow(
                createFlowRequest {
                    this.flowName = flowName
                    this.input = input.pack()
                }
            )
        require(response.status.isSuccess(), { "Error creating flow" })
        return response.flowId
    }

    fun runFlow(flowId: String): String {
        val response = client.startFlowRun(startFlowRunRequest { this.flowId = flowId })
        require(response.status.isSuccess(), { "Error running flow" })
        return response.runId
    }

    fun streamFlow(runId: String, observer: StreamObserver<FlowRunEvent>) =
        client.streamFlowRun(streamFlowRunRequest { this.runId = runId }, observer)

    fun submitInput(runId: String, inputId: String, input: Message) {
        val response =
            client.submitFlowRunInput(
                submitFlowRunInputRequest {
                    this.runId = runId
                    this.inputId = inputId
                    this.input = input.pack()
                }
            )
        require(response.status.isSuccess(), { "Error Submitting Flow Input" })
    }
}
