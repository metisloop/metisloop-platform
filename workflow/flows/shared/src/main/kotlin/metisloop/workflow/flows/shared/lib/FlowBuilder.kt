package metisloop.workflow.flows.shared.lib

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.graph.WorkflowGraph

interface FlowBuilder<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
> {

    fun name(): String

    fun build(): WorkflowGraph<INPUT, AGGREGATE, EVENT>
}
