package metisloop.workflow.flows.shared.lib

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.graph.builder.FluentWorkflowBuilder
import metisloop.workflow.graph.builder.WorkflowBuilderStart

/*
  This is a little trick to help with type inference when starting a flow definition
  without having to specify all the generic parameters explicitly.
*/
fun <INPUT : GeneratedMessage, AGGREGATE : GeneratedMessage, EVENT : GeneratedMessage> FlowBuilder<
    INPUT,
    AGGREGATE,
    EVENT,
>
    .buildFlow(): WorkflowBuilderStart<INPUT, AGGREGATE, EVENT> {

    return FluentWorkflowBuilder()
}
