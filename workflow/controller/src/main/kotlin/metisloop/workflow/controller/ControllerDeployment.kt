package metisloop.workflow.controller

import com.google.protobuf.GeneratedMessage
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.shared.lib.verticle.VerticleDeployer
import metisloop.workflow.domain.NodeConst
import metisloop.workflow.domain.verticle.BaseNodeVerticle
import metisloop.workflow.domain.verticle.InputNodeVerticle
import metisloop.workflow.graph.WorkflowGraph
import org.slf4j.LoggerFactory

class ControllerDeployment<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    private val workflowGraph: WorkflowGraph<INPUT, AGGREGATE, EVENT>,
    private val context: ControllerContext<INPUT, AGGREGATE, EVENT>,
    private val vertx: Vertx,
    private val config: JsonObject,
) {

    private val logger = LoggerFactory.getLogger(this::class.java)

    private var deployedVerticles: VerticleDeployer.DeployedVerticles? = null

    suspend fun deployAll(): Int {
        val nodes = workflowGraph.nodes
        val errorNode = workflowGraph.errorNode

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
                        put(NodeConst.WORKFLOW_ID, context.flowId)
                        put(NodeConst.RETRIES, node.retries)
                    }

                deployer.addWorker(
                    instances = 1,
                    config = nodeCfg,
                    factory = {
                        val verticle = node.verticle()
                        injectInputNode(verticle)
                        verticle
                    },
                )
                logger.info(
                    "✅ Queued deployment for [${node.nodeId}]${if (node == errorNode) " (ERROR NODE)" else ""}"
                )

                if (node != errorNode) queue += node.children.map { it.target }
            }
        }
        deployedVerticles = deployer.deployAll()
        return deployedVerticles!!.deployedIds().size
    }

    private fun injectInputNode(verticle: BaseNodeVerticle) {
        if (verticle is InputNodeVerticle<*, *, *>) {
            @Suppress("UNCHECKED_CAST")
            (verticle as InputNodeVerticle<INPUT, AGGREGATE, EVENT>).setDomain(context.domain)
        }
    }

    suspend fun unDeploy() {
        logger.info("Undeploying Nodes ...")
        deployedVerticles?.undeployAll()
    }
}
