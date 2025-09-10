package metisloop.workflow.controller.verticle

import com.google.protobuf.GeneratedMessage
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlinx.coroutines.launch
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.lib.verticle.VerticleDeployer
import metisloop.workflow.controller.CancelControllerRequest
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.ControllerDeployer
import metisloop.workflow.controller.ControllerResultHandler
import metisloop.workflow.controller.ControllerRouter
import metisloop.workflow.controller.ControllerState
import metisloop.workflow.controller.StartControllerRequest
import metisloop.workflow.controller.SubmitInputControllerRequest
import metisloop.workflow.controller.publisher.ControllerPublisher
import metisloop.workflow.domain.NodeResult
import metisloop.workflow.graph.WorkflowGraph
import metisloop.workflow.graph.WorkflowPrinter

@Suppress("unused")
class ControllerVerticle<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    private val context: ControllerContext<INPUT, AGGREGATE, EVENT>,
    private val workflowGraph: WorkflowGraph<INPUT, AGGREGATE, EVENT>,
) : BaseVerticle() {

    private val nodes = workflowGraph.nodes
    private val errorNode = workflowGraph.errorNode

    private lateinit var deployedVerticles: VerticleDeployer.DeployedVerticles
    private lateinit var state: ControllerState<AGGREGATE>
    private lateinit var deployer: ControllerDeployer<INPUT, AGGREGATE, EVENT>
    private lateinit var router: ControllerRouter<INPUT, AGGREGATE, EVENT>
    private lateinit var resultHandler: ControllerResultHandler<INPUT, AGGREGATE, EVENT>

    private val controllerPublisher =
        ControllerPublisher(
            workflowName = context.workflowName,
            workflowId = context.workflowId,
            runId = context.runId,
        ) { event ->
            vertx.eventBus().publish(context.eventAddress, event)
        }

    override fun resolveAddress(config: JsonObject): String = context.controllerAddress

    override suspend fun onStarted(config: JsonObject) {

        logInfo(WorkflowPrinter.printWorkflow(workflowGraph))

        state = ControllerState()
        deployer = ControllerDeployer(vertx, context)

        deployedVerticles = deployer.deployAll(config, nodes, errorNode, ::logInfo)

        router =
            ControllerRouter(
                context,
                controllerPublisher,
                workflowGraph,
                { address, message -> send(address, message as GeneratedMessage) },
                ::logInfo,
            )

        resultHandler =
            ControllerResultHandler(
                context,
                controllerPublisher,
                workflowGraph,
                { address, message -> send(address, message as GeneratedMessage) },
                ::logInfo,
            )

        logInfo("✅ Deployed ${deployedVerticles.deployedIds().size} nodes")
        setupRouting()
    }

    @MessageHandler
    fun onStartControllerRequest(msg: Message<StartControllerRequest>) {
        router.handleStartRequest(msg, nodes, state)
    }

    @MessageHandler
    fun onCancelControllerRequest(msg: Message<CancelControllerRequest>) {
        router.handleCancelRequest(msg, state, deployedVerticles, ::tidyUp)
    }

    @MessageHandler
    fun onNodeResult(msg: Message<NodeResult>) {
        resultHandler.handle(msg, state, router, deployedVerticles, ::tidyUp)
    }

    @MessageHandler
    fun onSubmitInputControllerRequest(msg: Message<SubmitInputControllerRequest>) {
        router.handleInputSubmission(msg, state)
    }

    private fun setupRouting() {
        (nodes + listOfNotNull(errorNode)).forEach { node ->
            subscribeVerticleAddress(context.resultNodeAddress(node.nodeId))
        }
    }

    private fun tidyUp(deployedVerticles: VerticleDeployer.DeployedVerticles) {
        logInfo(
            "🎉 Workflow ${context.workflowName} (execution ${context.workflowId}) complete. Cleaning up…"
        )

        launch {
            deployedVerticles.undeployAll()
            vertx.undeploy(deploymentID)
        }
    }
}
