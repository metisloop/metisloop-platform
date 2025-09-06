package metisloop.workflow.controller

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.Domain

data class ControllerContext<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    val workflowId: String,
    val runId: String,
    val workflowName: String,
    val controllerAddress: String,
    val eventAddress: String,
    val domain: Domain<INPUT, AGGREGATE, EVENT>,
) {

    fun inputNodeAddress(nodeId: String): String =
        "workflow.$workflowName.$workflowId.input.$nodeId"

    fun resultNodeAddress(nodeId: String): String =
        "workflow.$workflowName.$workflowId.result.$nodeId"

    companion object {
        fun <
            INPUT : GeneratedMessage,
            AGGREGATE : GeneratedMessage,
            EVENT : GeneratedMessage,
        > create(
            workflowId: String,
            runId: String,
            workflowName: String,
            eventAddress: String,
            codec: Domain<INPUT, AGGREGATE, EVENT>,
        ): ControllerContext<INPUT, AGGREGATE, EVENT> {
            return ControllerContext(
                workflowId = workflowId,
                runId = runId,
                workflowName = workflowName,
                controllerAddress = createControllerAddress(runId),
                eventAddress = eventAddress,
                domain = codec,
            )
        }
    }
}

fun createControllerAddress(runId: String): String {
    return "workflow.controller.$runId"
}
