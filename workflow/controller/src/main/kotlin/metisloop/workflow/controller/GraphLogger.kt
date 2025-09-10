package metisloop.workflow.controller

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.graph.Node

class GraphLogger<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    private val logInfo: (String) -> Unit,
) {

    fun logGraphEdges(
        nodes: List<Node<INPUT, AGGREGATE, EVENT>>,
        errorNode: Node<INPUT, AGGREGATE, EVENT>? = null,
    ) {
        val printed = mutableSetOf<Pair<String, String>>()
        val visited = mutableSetOf<String>()
        val queue = ArrayDeque(nodes)

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (visited.add(node.nodeId)) {
                if (node.children.isEmpty()) logInfo("  [${node.nodeId}] → [END]")
                node.children.forEach { edge ->
                    val label =
                        buildList {
                                if (edge.condition != null) add("condition")
                                if (edge.stopLoopIf != null) add("loop-exit")
                                if (edge.joinFromAny) add("joinFromAny")
                            }
                            .takeIf { it.isNotEmpty() }
                            ?.joinToString(prefix = " (", postfix = ")")

                    if (printed.add(node.nodeId to edge.target.nodeId)) {
                        logInfo("  [${node.nodeId}] → [${edge.target.nodeId}]${label ?: ""}")
                    }
                    queue += edge.target
                }
            }
        }

        errorNode?.let { logInfo("  [ERROR] → [${it.nodeId}] (error handler)") }
    }
}