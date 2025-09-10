package metisloop.workflow.controller

import com.google.protobuf.GeneratedMessage
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.shared.lib.verticle.VerticleDeployer
import metisloop.workflow.domain.NodeConst
import metisloop.workflow.graph.Node

class WorkflowDeployer<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    private val vertx: Vertx,
    private val context: ControllerContext<INPUT, AGGREGATE, EVENT>,
) {

    suspend fun deployAll(
        config: JsonObject,
        nodes: List<Node<INPUT, AGGREGATE, EVENT>>,
        errorNode: Node<INPUT, AGGREGATE, EVENT>? = null,
        logInfo: (String) -> Unit,
    ): VerticleDeployer.DeployedVerticles {
        val deployer = VerticleDeployer(vertx, config)
        val visited = mutableSetOf<String>()
        val queue = ArrayDeque(nodes + listOfNotNull(errorNode))

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (visited.add(node.nodeId)) {
                val nodeCfg =
                    config.copy().apply {
                        put(NodeConst.INPUT_ADDRESS, context.inputNodeAddress(node.nodeId))
                        put(NodeConst.RESULT_ADDRESS, context.resultNodeAddress(node.nodeId))
                        put(NodeConst.NODE_ID, node.nodeId)
                        put(NodeConst.WORKFLOW_ID, context.workflowId)
                        put(NodeConst.RETRIES, node.retries)
                    }

                deployer.addWorker(instances = 1, config = nodeCfg, factory = { node.verticle() })
                logInfo(
                    "✅ Queued deployment for [${node.nodeId}]${if (node == errorNode) " (ERROR NODE)" else ""}"
                )

                if (node != errorNode) queue += node.children.map { it.target }
            }
        }
        return deployer.deployAll()
    }

    fun buildParentCountMap(nodes: List<Node<INPUT, AGGREGATE, EVENT>>): Map<String, Int> =
        nodes
            .flatMap { parent ->
                parent.children.filter { !it.joinFromAny }.map { it.target.nodeId }
            }
            .groupingBy { it }
            .eachCount()

    fun findTerminalNodes(nodes: List<Node<INPUT, AGGREGATE, EVENT>>): Set<String> =
        nodes.filter { it.children.isEmpty() }.mapTo(hashSetOf()) { it.nodeId }
}