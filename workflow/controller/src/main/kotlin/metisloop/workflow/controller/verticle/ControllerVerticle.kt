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
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.controller.ControllerResultHandler
import metisloop.workflow.controller.ControllerRouter
import metisloop.workflow.controller.ControllerState
import metisloop.workflow.controller.ControllerStateRecoveryCompleted
import metisloop.workflow.controller.ControllerStateRecoveryStarted
import metisloop.workflow.controller.ControllerStateReplayer
import metisloop.workflow.controller.StartControllerRequest
import metisloop.workflow.controller.SubmitInputControllerRequest
import metisloop.workflow.controller.controllerEvent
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
    private lateinit var stateReplayer: ControllerStateReplayer<INPUT, AGGREGATE, EVENT>
    private lateinit var deployment: ControllerDeployment<INPUT, AGGREGATE, EVENT>
    private lateinit var router: ControllerRouter<INPUT, AGGREGATE, EVENT>
    private lateinit var resultHandler: ControllerResultHandler<INPUT, AGGREGATE, EVENT>
    private lateinit var publisher: ControllerPublisher

    override fun resolveAddresses(config: JsonObject) = buildList { add(context.controllerAddress) }

    override suspend fun onStarted(config: JsonObject) {
        logInfo(
            "🚀 Starting Controller for workflow '${context.flowName}' (flowId: ${context.flowId}, runId: ${context.runId})"
        )
        logInfo(WorkflowPrinter.printWorkflow(workflowGraph))
        logInfo("📋 Controller listening on address: ${context.controllerAddress}")

        state = ControllerState()
        if (context.enableStateRecovery) {
            stateReplayer = ControllerStateReplayer(context.domain, context, state)
            return logInfo(
                "🔄 State recovery enabled - waiting for events to rebuild state (flow: ${context.flowName}, flowId: ${context.flowId})"
            )
        }

        logInfo("✅ State recovery disabled - starting with fresh state")
        setupController(state)
    }

    @MessageHandler
    fun onStateRecoveryStarted(msg: Message<ControllerStateRecoveryStarted>) {
        logInfo("🔄 State recovery started - ready to process controller events")
    }

    @MessageHandler
    fun onControllerEvent(msg: Message<ControllerEvent>) {
        val controllerEvent = msg.body()
        logInfo(
            "🔄 Replaying event #${controllerEvent.sequenceNumber}: ${controllerEvent.eventCase }}"
        )
        stateReplayer.replay(controllerEvent)
    }

    @MessageHandler
    suspend fun onStateRecoveryCompleted(msg: Message<ControllerStateRecoveryCompleted>) {
        logInfo(
            "✅ State recovery completed - ${state.pendingInputEvents.size} pending input(s), ${state.terminalDone.size} completed node(s)"
        )
        if (state.pendingInputEvents.isNotEmpty()) {
            logInfo("⏳ Pending inputs: ${state.pendingInputEvents.keys.joinToString(", ")}")
        }
        setupController(state, publishRecoveryEvent = true)
    }

    @MessageHandler
    fun onStartControllerRequest(msg: Message<StartControllerRequest>) {
        logInfo("▶️  Received start request for workflow '${context.flowName}'")
        router.handleStartRequest(msg)
    }

    @MessageHandler
    fun onCancelControllerRequest(msg: Message<CancelControllerRequest>) {
        val request = msg.body()
        logInfo("⏹️  Received cancel request (forced: ${request.force}, reason: ${request.reason})")
        router.handleCancelRequest(msg, ::tidyUp)
    }

    @MessageHandler
    fun onNodeResult(msg: Message<NodeResult>) {
        val result = msg.body()
        logInfo("📨 Received node result from '${result.nodeId}'")
        resultHandler.handle(msg, ::tidyUp)
    }

    @MessageHandler
    fun onSubmitInputControllerRequest(msg: Message<SubmitInputControllerRequest>) {
        val request = msg.body()
        logInfo("📥 Received input submission for inputId: ${request.inputId}")
        router.handleInputSubmission(msg)
    }

    private suspend fun setupController(
        state: ControllerState<AGGREGATE>,
        publishRecoveryEvent: Boolean = false,
    ) {
        logInfo("🔧 Setting up controller components...")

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

        logInfo("🚀 Deploying ${nodes.size} workflow node(s)...")
        val deployedCount = deployment.deployAll()
        logInfo("✅ Successfully deployed $deployedCount node(s)")

        logInfo("🔌 Setting up routing for deployed nodes...")
        router.setupRouting(::subscribeVerticleAddress)
        logInfo("✅ Routing setup complete")

        if (publishRecoveryEvent) {
            logInfo("📢 Publishing FlowRecovered event")
            publisher.publishFlowRecoveredEvent()
        }

        logInfo("🎯 Controller ready - workflow '${context.flowName}' is now operational")
    }

    private fun tidyUp() {
        logInfo("🎉 Workflow '${context.flowName}' completed (flowId: ${context.flowId})")
        logInfo("🧹 Cleaning up - undeploying ${nodes.size} node(s) and controller...")
        launch {
            deployment.unDeploy()
            vertx.undeploy(deploymentID)
            logInfo("✅ Cleanup complete - all resources released")
        }
    }
}
