package metisloop.workflow.graph

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.verticle.BaseNodeVerticle

// --------------------------------------------------
//  Core Graph Model  (per-node retry budget + error handling)
// --------------------------------------------------

data class Node<INPUT : GeneratedMessage, AGGREGATE : GeneratedMessage, EVENT : GeneratedMessage>(
    val nodeId: String,
    val verticle: () -> BaseNodeVerticle,
    val children: MutableList<Edge<INPUT, AGGREGATE, EVENT>> = mutableListOf(),
    var retries: Int = 0,
)

data class Edge<INPUT : GeneratedMessage, AGGREGATE : GeneratedMessage, EVENT : GeneratedMessage>(
    val target: Node<INPUT, AGGREGATE, EVENT>,
    val condition: ((AGGREGATE) -> Boolean)? = null,
    val stopLoopIf: ((AGGREGATE) -> Boolean)? = null,
    val joinFromAny: Boolean = false,
)

// --------------------------------------------------
//  Workflow Graph (introspectable output)
// --------------------------------------------------

data class WorkflowGraph<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(val nodes: List<Node<INPUT, AGGREGATE, EVENT>>, val errorNode: Node<INPUT, AGGREGATE, EVENT>?)
