package metisloop.workflow.flows.shared

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.graph.builder.FluentWorkflowBuilder
import metisloop.workflow.graph.builder.WorkflowBuilderStart

fun <
        INPUT : GeneratedMessage,
        AGGREGATE : GeneratedMessage,
        EVENT : GeneratedMessage,
        > FlowBuilder<INPUT, AGGREGATE, EVENT>.buildFlow():
        WorkflowBuilderStart<INPUT, AGGREGATE, EVENT> {

    return FluentWorkflowBuilder()
}