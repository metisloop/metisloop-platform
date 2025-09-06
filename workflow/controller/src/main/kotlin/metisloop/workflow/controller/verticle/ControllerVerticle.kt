package metisloop.workflow.controller.verticle

import com.google.protobuf.GeneratedMessage
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.lib.verticle.VerticleDeployer
import metisloop.workflow.controller.CancelControllerRequest
import metisloop.workflow.controller.CancelControllerResponse
import metisloop.workflow.controller.ControllerConst
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.Domain
import metisloop.workflow.controller.NodeResult
import metisloop.workflow.controller.NodeResult.NodeError
import metisloop.workflow.controller.StartControllerRequest
import metisloop.workflow.controller.StartControllerResponse
import metisloop.workflow.controller.SubmitInputControllerRequest
import metisloop.workflow.controller.startControllerResponse
import metisloop.workflow.controller.submitInputControllerResponse
import metisloop.workflow.controller.workflow.WorkflowPublisher
import metisloop.workflow.graph.Node

@Suppress("unused")
class ControllerVerticle<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
>(
    private val context: ControllerContext<INPUT, AGGREGATE, EVENT>,
    private val nodes: List<Node<INPUT, AGGREGATE, EVENT>>,
    private val errorNode: Node<INPUT, AGGREGATE, EVENT>? = null,
) : BaseVerticle() {

    // ---- State tracking ----

    private val cancelled = AtomicBoolean(false)
    private val cancellationReason = AtomicReference<String>()
    private val currentRunningNodes = ConcurrentHashMap.newKeySet<String>()
    private val latestAggregate = AtomicReference<AGGREGATE>()

    private val deploymentIds = mutableListOf<String>()

    val completionCount: MutableMap<String, AtomicInteger> = ConcurrentHashMap()
    val terminalDone: MutableSet<String> = mutableSetOf()

    private val nodeIdToNode = mutableMapOf<String, Node<INPUT, AGGREGATE, EVENT>>()
    private val parentCountMap = mutableMapOf<String, Int>()
    private val terminalNodeIds = mutableSetOf<String>()

    private val pendingInputEvents = mutableMapOf<String, String>() // eventId -> nodeId address

    private val workflowPublisher =
        WorkflowPublisher(
            workflowName = context.workflowName,
            workflowId = context.workflowId,
            runId = context.runId,
        ) { event ->
            vertx.eventBus().publish(context.eventAddress, event)
        }

    // ---- Lifecycle ----
    override fun resolveAddress(config: JsonObject): String = context.controllerAddress

    override suspend fun onStarted(config: JsonObject) {
        logInfo("Graph structure for ${context.workflowName} (execution: ${context.workflowId})")
        logGraphEdges()

        parentCountMap.putAll(buildParentCountMap())
        terminalNodeIds.addAll(findTerminalNodes())
        deploymentIds.addAll(deployAllNodes(config))
        logInfo("✅ Deployed ${deploymentIds.size} nodes")

        setupRouting()
    }

    @MessageHandler
    fun onStartControllerRequest(msg: Message<StartControllerRequest>) {
        if (cancelled.get()) {
            logInfo("🛑 Workflow start rejected - already cancelled")
            msg.reply(
                startControllerResponse {
                    this.success = false
                    this.errorMessage = "Workflow is cancelled"
                }
            )
            return
        }

        val request = msg.body()
        val startNode = nodes.firstOrNull() ?: error("Workflow has no start node")
        val inputAddress = context.inputNodeAddress(startNode.nodeId)

        logInfo("⚡️ Start message → $inputAddress")

        val codec = context.domain
        val emptyAggregate = codec.createEmptyAggregate()
        latestAggregate.set(emptyAggregate)

        workflowPublisher.publishWorkflowStartedEvent()
        workflowPublisher.publishNodeStartedEvent(startNode.nodeId)
        currentRunningNodes.add(startNode.nodeId)

        val input = codec.unpackInput(request.input)
        send(inputAddress, input)

        msg.reply(StartControllerResponse.newBuilder().setSuccess(true).build())
    }

    @MessageHandler
    fun onCancelControllerRequest(msg: Message<CancelControllerRequest>) {
        val request = msg.body()
        val reason = request.reason.takeIf { it.isNotBlank() } ?: "user_requested"

        logInfo(
            "🛑 Cancellation requested for workflow ${context.workflowId} (force=${request.force}, reason=$reason)"
        )

        if (!cancelled.compareAndSet(false, true)) {
            logInfo("⚠️ Workflow already cancelled")
            msg.reply(CancelControllerResponse.newBuilder().setSuccess(false).build())
            return
        }

        cancellationReason.set(reason)
        if (request.force) {
            logInfo("⚡ Force cancellation - immediate termination")
            handleForceCancellation(deploymentIds, reason)
        } else {
            logInfo("🤝 Graceful cancellation - waiting for current nodes to complete")
            handleGracefulCancellation(reason)
        }

        msg.reply(CancelControllerResponse.newBuilder().setSuccess(true).build())
    }

    @MessageHandler
    fun onNodeResult(msg: Message<NodeResult>) {
        val result = msg.body()
        val domain = context.domain
        val nodeId = result.nodeId
        val node = nodeIdToNode[nodeId] ?: error("Unknown node ID: $nodeId")
        // Apply events to aggregate
        val newAggregate =
            result.eventsList
                .map { domain.unpackEvent(it) }
                .fold(latestAggregate.get()) { agg, event -> domain.applyEvent(agg, event) }

        latestAggregate.set(newAggregate)

        when (result.nodeResultType) {
            NodeResult.NodeResultType.NODE_RESULT_PROCESSED -> {
                handleNodeProcessed(node, result, domain)
            }

            NodeResult.NodeResultType.NODE_RESULT_INPUT_REQUESTED -> {
                handleNodeInputRequested(node, result, domain)
            }
            else -> {
                error("Unknown node result type: ${result.nodeResultType}")
            }
        }
    }

    @MessageHandler
    fun onSubmitInputControllerRequest(msg: Message<SubmitInputControllerRequest>) {
        logInfo("Handling SubmitInputControllerRequest message")
        val request = msg.body()
        val inputAddress =
            pendingInputEvents.remove(request.inputId)
                ?: return msg.reply(
                    submitInputControllerResponse {
                        this.success = false
                        this.errorMessage = "Input id not found or already processed"
                    }
                )
        val input = context.domain.unpackInput(request.input)
        logInfo("Submitting input to address: $inputAddress")
        send(inputAddress, input)

        workflowPublisher.publishNodeInputReceived("blag", request.inputId, request.input)

        return msg.reply(submitInputControllerResponse { this.success = true })
    }

    private fun handleNodeInputRequested(
        node: Node<INPUT, AGGREGATE, EVENT>,
        result: NodeResult,
        codec: Domain<INPUT, AGGREGATE, EVENT>,
    ) {
        val eventId = UUID.randomUUID().toString()
        pendingInputEvents[eventId] = context.inputNodeAddress(node.nodeId)
        logInfo("📬 Input Requested from [${node.nodeId}] with event id: [$eventId]")
        workflowPublisher.publishNodeInputRequested(node.nodeId, eventId, result.eventsList)
    }

    private fun handleNodeProcessed(
        node: Node<INPUT, AGGREGATE, EVENT>,
        result: NodeResult,
        codec: Domain<INPUT, AGGREGATE, EVENT>,
    ) {
        logInfo("📬 Result from [${node.nodeId}]")
        workflowPublisher.publishNodeFlowEvents(node.nodeId, result.eventsList)
        currentRunningNodes.remove(node.nodeId)
        val aggregate = latestAggregate.get()
        if (result.hasError()) {
            handleNodeError(node.nodeId, aggregate, result.error, deploymentIds)
            return
        }

        workflowPublisher.publishNodeCompletedEvent(node.nodeId)

        // Special cases
        if (node == errorNode) {
            finishWorkflow(success = true, fromNode = node.nodeId)
            return
        }

        if (cancelled.get()) {
            finishWorkflow(cancelled = true, fromNode = node.nodeId, aggregate = aggregate)
            return
        }

        // Normal children routing
        routeChildren(node, aggregate)

        // Check for workflow completion
        if (node.nodeId in terminalNodeIds && terminalDone.add(node.nodeId)) {
            logInfo(
                "✅ Terminal [${node.nodeId}] done (${terminalDone.size}/${terminalNodeIds.size})"
            )
            if (terminalDone.containsAll(terminalNodeIds)) {
                if (cancelled.get()) {
                    finishWorkflow(cancelled = true, fromNode = node.nodeId, aggregate = aggregate)
                } else {
                    finishWorkflow(success = true)
                }
            }
        }
    }

    // ---- Workflow logic ----
    private fun routeChildren(node: Node<INPUT, AGGREGATE, EVENT>, aggregate: AGGREGATE) {
        node.children.forEach { edge ->
            val childId = edge.target.nodeId

            if (cancelled.get()) {
                logInfo("🛑 Skipping edge [${node.nodeId}] → [$childId] due to cancellation")
                return@forEach
            }
            if (edge.stopLoopIf?.invoke(aggregate) == true) {
                logInfo("🔁 Loop stop: skipping edge → $childId")
                return@forEach
            }
            if (edge.condition?.invoke(aggregate) == false) {
                logInfo("🚫 Condition failed → $childId")
                return@forEach
            }

            val needed = if (edge.joinFromAny) 1 else parentCountMap[childId] ?: 1
            val seen =
                completionCount.computeIfAbsent(childId) { AtomicInteger() }.incrementAndGet()

            if (edge.joinFromAny || seen >= needed) {
                completionCount.remove(childId)
                workflowPublisher.publishNodeStartedEvent(childId)
                currentRunningNodes.add(childId)
                send(context.inputNodeAddress(childId), aggregate)
                logInfo(
                    "➡️  [${node.nodeId}] → [$childId] (joinFrom${if (edge.joinFromAny) "ANY" else "ALL"})"
                )
            } else {
                logInfo("⏳ Waiting $seen/$needed parents for [$childId]")
            }
        }
    }

    private fun finishWorkflow(
        success: Boolean = false,
        cancelled: Boolean = false,
        fromNode: String? = null,
        aggregate: AGGREGATE? = null,
    ) {
        when {
            success -> workflowPublisher.publishWorkflowCompletedEvent()
            cancelled ->
                workflowPublisher.publishWorkflowCancelledEvent(
                    cancellationReason.get() ?: "unknown",
                    forced = false,
                    fromNode,
                )
            else -> error("Invalid workflow finish state")
        }
        tidyUp(deploymentIds)
    }

    private fun handleForceCancellation(deploymentIds: List<String>, reason: String) {
        workflowPublisher.publishWorkflowCancelledEvent(
            reason,
            forced = true,
            currentRunningNodes.firstOrNull(),
        )
        tidyUp(deploymentIds)
    }

    private fun handleGracefulCancellation(reason: String) {
        logInfo(
            "🕐 Graceful cancellation in progress - current nodes: ${currentRunningNodes.joinToString()}"
        )
    }

    // ---- Deployment & Routing ----
    private suspend fun deployAllNodes(config: JsonObject): List<String> {
        val deployer = VerticleDeployer(vertx, config)
        val visited = mutableSetOf<String>()
        val queue = ArrayDeque(nodes + listOfNotNull(errorNode))

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (visited.add(node.nodeId)) {
                val nodeCfg =
                    config.copy().apply {
                        put(
                            ControllerConst.NodeConfig.INPUT_ADDRESS,
                            context.inputNodeAddress(node.nodeId),
                        )
                        put(
                            ControllerConst.NodeConfig.RESULT_ADDRESS,
                            context.resultNodeAddress(node.nodeId),
                        )
                        put(ControllerConst.NodeConfig.NODE_ID, node.nodeId)
                        put(ControllerConst.NodeConfig.WORKFLOW_ID, context.workflowId)
                        put(ControllerConst.NodeConfig.RETRIES, node.retries)
                    }

                deployer.addWorker(
                    instances = 1,
                    config = nodeCfg,
                    factory = {
                        node.verticle().also { it.setServiceProvider(context.serviceProvider) }
                    },
                )
                logInfo(
                    "✅ Queued deployment for [${node.nodeId}]${if (node == errorNode) " (ERROR NODE)" else ""}"
                )

                if (node != errorNode) queue += node.children.map { it.target }
            }
        }
        return deployer.deployAll()
    }

    private fun setupRouting() {
        (nodes + listOfNotNull(errorNode)).forEach { node ->
            subscribeVerticleAddress(context.resultNodeAddress(node.nodeId))
            nodeIdToNode[node.nodeId] = node
        }
    }

    // ---- Error handling ----
    private fun handleNodeError(
        failedNodeId: String,
        aggregate: AGGREGATE,
        error: NodeError,
        deploymentIds: List<String>,
    ) {
        logInfo("🚨 Error in node [$failedNodeId]: ${error.errorMessage}")
        workflowPublisher.publishNodeFailedEvent(failedNodeId, error.errorMessage)

        when {
            errorNode != null && !cancelled.get() -> {
                logInfo("🔄 Routing to error node [${errorNode.nodeId}]")
                workflowPublisher.publishNodeStartedEvent(errorNode.nodeId)
                currentRunningNodes.add(errorNode.nodeId)
                send(context.inputNodeAddress(errorNode.nodeId), aggregate)
            }
            cancelled.get() -> {
                logInfo("🛑 Error occurred in cancelled workflow - terminating")
                workflowPublisher.publishWorkflowCancelledEvent(
                    cancellationReason.get() ?: "unknown",
                    forced = false,
                    failedNodeId,
                )
                tidyUp(deploymentIds)
            }
            else -> {
                logInfo("❌ No error node defined - workflow failed")
                workflowPublisher.publishWorkflowFailedEvent(failedNodeId, error)
                tidyUp(deploymentIds)
            }
        }
    }

    // ---- Graph analysis ----
    private fun buildParentCountMap(): Map<String, Int> =
        nodes
            .flatMap { parent ->
                parent.children.filter { !it.joinFromAny }.map { it.target.nodeId }
            }
            .groupingBy { it }
            .eachCount()

    private fun findTerminalNodes(): Set<String> =
        nodes.filter { it.children.isEmpty() }.mapTo(hashSetOf()) { it.nodeId }

    private fun logGraphEdges() {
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

    // ---- Cleanup ----
    private fun tidyUp(deploymentIds: List<String>) {
        logInfo(
            "🎉 Workflow ${context.workflowName} (execution ${context.workflowId}) complete. Cleaning up…"
        )
        deploymentIds.forEach { id ->
            logInfo("🧹 Undeploying $id")
            vertx.undeploy(id)
        }
        vertx.undeploy(deploymentID)
    }
}
