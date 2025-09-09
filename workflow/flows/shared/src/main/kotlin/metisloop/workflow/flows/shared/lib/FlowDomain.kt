package metisloop.workflow.flows.shared.lib

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.Domain

interface FlowDomain<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
> : Domain<INPUT, AGGREGATE, EVENT> {

    fun workflowName(): String
}
