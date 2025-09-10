package metisloop.workflow.controller.ext

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.verticle.ControllerVerticle
import metisloop.workflow.graph.Node
import metisloop.workflow.graph.WorkflowGraph

@Suppress("UNCHECKED_CAST")
fun WorkflowGraph<*, *, *>.buildController(ctx: ControllerContext<*, *, *>) =
    ControllerVerticle(
        ctx as ControllerContext<GeneratedMessage, GeneratedMessage, GeneratedMessage>,
        this as WorkflowGraph<GeneratedMessage, GeneratedMessage, GeneratedMessage>
    )
