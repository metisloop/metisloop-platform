package metisloop.services.flow.api.client

import com.google.protobuf.Message
import io.grpc.stub.StreamObserver
import metisloop.services.flow.api.FlowRun
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.flow.api.GetLastFlowRunEventResponse
import metisloop.services.flow.api.ListFlowRunsRequestKt.FlowRunsFilterKt.flowIds
import metisloop.services.flow.api.ListFlowRunsRequestKt.flowRunsFilter
import metisloop.services.flow.api.StartFlowRunRequest
import metisloop.services.flow.api.StartFlowRunRequestKt.flowRunOptions
import metisloop.services.flow.api.createFlowRequest
import metisloop.services.flow.api.getLastFlowRunEventRequest
import metisloop.services.flow.api.listFlowRunsRequest
import metisloop.services.flow.api.listPendingFlowRunInputsRequest
import metisloop.services.flow.api.startFlowRunRequest
import metisloop.services.flow.api.streamFlowRunRequest
import metisloop.services.flow.api.submitFlowRunInputRequest
import metisloop.shared.lib.ext.isSuccess
import metisloop.shared.lib.ext.pack

class FlowService(val client: FlowServiceClient) {

    fun createAndRunFlow(
        flowName: String,
        input: Message,
        observer: StreamObserver<FlowRunEvent>,
        options: StartFlowRunRequest.FlowRunOptions = flowRunOptions {},
    ): String {
        val workflowId = createFlow(flowName, input)
        val runId = runFlow(workflowId, options)
        streamFlow(runId, observer)
        return runId
    }

    fun fetchFlowRunsByFlowId(flowIds: List<String>): List<FlowRun> {
        val response =
            client.listFlowRuns(
                listFlowRunsRequest {
                    this.filter = flowRunsFilter {
                        this.flowIds = flowIds { this.flowIds.addAll(flowIds) }
                    }
                }
            )
        require(response.status.isSuccess(), { "Error listing flow runs for flow ids : $flowIds" })
        return response.flowRunList
    }

    fun fetchFlowRunsByRef(ref: String): List<FlowRun> {
        val response =
            client.listFlowRuns(
                listFlowRunsRequest { this.filter = flowRunsFilter { this.ref = ref } }
            )
        require(response.status.isSuccess(), { "Error listing flow runs for ref : $ref" })
        return response.flowRunList
    }

    fun fetchFlowRunById(flowRunId: String): FlowRun? {
        val response =
            client.listFlowRuns(
                listFlowRunsRequest { this.filter = flowRunsFilter { this.flowRunId = flowRunId } }
            )
        require(
            response.status.isSuccess(),
            { "Error listing flow runs for flow run id : $flowRunId" },
        )
        return response.flowRunList.firstOrNull()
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

    fun runFlow(
        flowId: String,
        options: StartFlowRunRequest.FlowRunOptions = flowRunOptions {},
    ): String {
        val response =
            client.startFlowRun(
                startFlowRunRequest {
                    this.flowId = flowId
                    this.options = options
                }
            )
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

    fun getLastFlowRunEvent(runId: String): GetLastFlowRunEventResponse {
        val response = client.getLastFlowRunEvent(getLastFlowRunEventRequest { this.runId = runId })
        require(response.status.isSuccess(), { "Error getting last flow run event" })
        return response
    }

    fun fetchPendingFlowRunInputs(flowRunId: String): List<String> {
        val response =
            client.listPendingFlowRunInputs(
                listPendingFlowRunInputsRequest { this.runId = flowRunId }
            )
        require(
            response.status.isSuccess(),
            { "Error fetching pending flow run inputs for run id: $flowRunId" },
        )
        return response.inputsList.map { it.inputId }
    }
}
