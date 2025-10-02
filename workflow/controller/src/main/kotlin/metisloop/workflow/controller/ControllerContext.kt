package metisloop.workflow.controller

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.Domain

data class ControllerContext<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    val flowId: String,
    val runId: String,
    val flowName: String,
    val controllerAddress: String,
    val eventAddress: String,
    val domain: Domain<INPUT, AGGREGATE, EVENT>,
    val enableStateRecovery: Boolean = false,
    val hibernateEnabled: Boolean = false,
) {

    fun inputNodeAddress(nodeId: String): String = "workflow.$flowName.$flowId.input.$nodeId"

    fun resultNodeAddress(nodeId: String): String = "workflow.$flowName.$flowId.result.$nodeId"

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
            domain: Domain<INPUT, AGGREGATE, EVENT>,
            hibernateEnabled: Boolean = false,
            enableStateRecovery: Boolean = false,
        ): ControllerContext<INPUT, AGGREGATE, EVENT> {
            return ControllerContext(
                flowId = workflowId,
                runId = runId,
                flowName = workflowName,
                controllerAddress = createControllerAddress(runId),
                eventAddress = eventAddress,
                domain = domain,
                hibernateEnabled = hibernateEnabled,
                enableStateRecovery = enableStateRecovery,
            )
        }
    }
}

fun createControllerAddress(runId: String): String {
    return "workflow.controller.$runId"
}
