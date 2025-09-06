package metisloop.workflow.controller

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.controller.verticle.ControllerVerticle
import metisloop.workflow.graph.Node
import metisloop.workflow.graph.WorkflowGraph

@Suppress("UNCHECKED_CAST")
fun WorkflowGraph<*, *, *>.toController(ctx: ControllerContext<*, *, *>) =
    ControllerVerticle(
        ctx as ControllerContext<GeneratedMessage, GeneratedMessage, GeneratedMessage>,
        nodes as List<Node<GeneratedMessage, GeneratedMessage, GeneratedMessage>>,
        errorNode as Node<GeneratedMessage, GeneratedMessage, GeneratedMessage>?,
    )
