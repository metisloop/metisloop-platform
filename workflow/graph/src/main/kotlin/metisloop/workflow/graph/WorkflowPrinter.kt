package metisloop.workflow.graph

object WorkflowPrinter {

    fun printWorkflow(workflowGraph: WorkflowGraph<*, *, *>): String {
        val printed = mutableSetOf<Pair<String, String>>()
        val visited = mutableSetOf<String>()
        val nodes = workflowGraph.nodes
        val errorNode = workflowGraph.errorNode
        val queue = ArrayDeque(nodes)
        val stringBuilder = StringBuilder().appendLine()
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (visited.add(node.nodeId)) {
                if (node.children.isEmpty()) stringBuilder.appendLine("  [${node.nodeId}] → [END]")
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
                        stringBuilder.appendLine(
                            "  [${node.nodeId}] → [${edge.target.nodeId}]${label ?: ""}"
                        )
                    }
                    queue += edge.target
                }
            }
        }

        errorNode?.let { stringBuilder.appendLine("  [ERROR] → [${it.nodeId}] (error handler)") }
        return stringBuilder.toString()
    }
}
