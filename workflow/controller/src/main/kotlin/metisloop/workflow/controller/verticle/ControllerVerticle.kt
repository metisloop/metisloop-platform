package metisloop.workflow.controller.verticle

import com.google.protobuf.GeneratedMessage
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlinx.coroutines.launch
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.controller.CancelControllerRequest
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.ControllerDeployment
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

    private lateinit var state: ControllerState<AGGREGATE>
    private lateinit var deployment: ControllerDeployment<INPUT, AGGREGATE, EVENT>
    private lateinit var router: ControllerRouter<INPUT, AGGREGATE, EVENT>
    private lateinit var resultHandler: ControllerResultHandler<INPUT, AGGREGATE, EVENT>
    private lateinit var publisher: ControllerPublisher

    override fun resolveAddresses(config: JsonObject) = buildList { add(context.controllerAddress) }

    override suspend fun onStarted(config: JsonObject) {

        logInfo(WorkflowPrinter.printWorkflow(workflowGraph))

        state = ControllerState()
        deployment = ControllerDeployment(workflowGraph, context, vertx, config)
        publisher = ControllerPublisher(context) { address, message -> publish(address, message) }

        router =
            ControllerRouter(
                workflowGraph,
                context,
                state,
                publisher,
                { address, message -> send(address, message) },
            )

        resultHandler =
            ControllerResultHandler(
                workflowGraph,
                context,
                state,
                router,
                publisher,
                { address, message -> send(address, message) },
            )

        logInfo("Deploying Workflow Nodes ...")
        val deployedCount = deployment.deployAll()
        logInfo("✅ Deployed $deployedCount nodes")
        router.setupRouting(::subscribeVerticleAddress)
    }

    @MessageHandler
    fun onStartControllerRequest(msg: Message<StartControllerRequest>) {
        router.handleStartRequest(msg)
    }

    @MessageHandler
    fun onCancelControllerRequest(msg: Message<CancelControllerRequest>) {
        router.handleCancelRequest(msg, ::tidyUp)
    }

    @MessageHandler
    fun onNodeResult(msg: Message<NodeResult>) {
        resultHandler.handle(msg, ::tidyUp)
    }

    @MessageHandler
    fun onSubmitInputControllerRequest(msg: Message<SubmitInputControllerRequest>) {
        router.handleInputSubmission(msg)
    }

    private fun tidyUp() {
        logInfo(
            "🎉 Workflow ${context.flowName} (execution ${context.flowId}) complete. Cleaning up…"
        )
        launch {
            deployment.unDeploy()
            vertx.undeploy(deploymentID)
        }
    }
}
