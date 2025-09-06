package metisloop.workflow.flows.shared

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.graph.Domain

interface FlowDomain<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
> : Domain<INPUT, AGGREGATE, EVENT> {

    fun workflowName(): String
}
