package metisloop.workflow.controller.verticle

import com.google.protobuf.GeneratedMessage
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.lib.verticle.VerticleDeployer
import metisloop.workflow.controller.CancelControllerRequest
import metisloop.workflow.controller.CancelControllerResponse
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.StartControllerRequest
import metisloop.workflow.controller.StartControllerResponse
import metisloop.workflow.controller.SubmitInputControllerRequest
import metisloop.workflow.controller.publisher.ControllerPublisher
import metisloop.workflow.controller.startControllerResponse
import metisloop.workflow.controller.submitInputControllerResponse
import metisloop.workflow.domain.Domain
import metisloop.workflow.domain.NodeConst
import metisloop.workflow.domain.NodeResult
import metisloop.workflow.domain.NodeResult.NodeError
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
    private val cleanupInProgress = AtomicBoolean(false)

    private lateinit var deployedVerticles: VerticleDeployer.DeployedVerticles

    val completionCount: MutableMap<String, AtomicInteger> = ConcurrentHashMap()
    val terminalDone: MutableSet<String> = mutableSetOf()

    private val nodeIdToNode = mutableMapOf<String, Node<INPUT, AGGREGATE, EVENT>>()
    private val parentCountMap = mutableMapOf<String, Int>()
    private val terminalNodeIds = mutableSetOf<String>()

    private val pendingInputEvents = mutableMapOf<String, String>() // eventId -> nodeId address

    private val controllerPublisher =
        ControllerPublisher(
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
        deployedVerticles = deployAllNodes(config)
        logInfo("✅ Deployed ${deployedVerticles.deployedIds().size} nodes")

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

        val domain = context.domain
        val emptyAggregate = domain.createEmptyAggregate()
        latestAggregate.set(emptyAggregate)

        controllerPublisher.publishWorkflowStartedEvent()
        controllerPublisher.publishNodeStartedEvent(startNode.nodeId)
        currentRunningNodes.add(startNode.nodeId)

        val input = domain.unpackInput(request.input)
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
            handleForceCancellation(reason)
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
        logInfo("📩 Result message received from node [$nodeId]")

        val node = nodeIdToNode[nodeId] ?: error("Unknown node ID: $nodeId")
        // Apply events to aggregate
        val newAggregate =
            result.eventsList
                .map { domain.unpackEvent(it) }
                .onEach { logInfo("Event Produced : $it") }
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

        controllerPublisher.publishNodeInputReceived("blag", request.inputId, request.input)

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
        controllerPublisher.publishNodeInputRequested(node.nodeId, eventId, result.eventsList)
    }

    private fun handleNodeProcessed(
        node: Node<INPUT, AGGREGATE, EVENT>,
        result: NodeResult,
        codec: Domain<INPUT, AGGREGATE, EVENT>,
    ) {
        logInfo("📬 Result from [${node.nodeId}]")
        controllerPublisher.publishNodeFlowEvents(node.nodeId, result.eventsList)
        currentRunningNodes.remove(node.nodeId)
        val aggregate = latestAggregate.get()
        if (result.hasError()) {
            handleNodeError(node.nodeId, aggregate, result.error)
            return
        }

        controllerPublisher.publishNodeCompletedEvent(node.nodeId)

        // Special cases
        if (node == errorNode) {
            finishWorkflow(success = true, fromNode = node.nodeId)
            return
        }

        if (cancelled.get()) {
            finishWorkflow(cancelled = true, fromNode = node.nodeId, aggregate = aggregate)
            return
        }

        // Check for workflow completion BEFORE routing children to prevent race condition
        val isTerminalNode = node.nodeId in terminalNodeIds && terminalDone.add(node.nodeId)
        val shouldFinish = isTerminalNode && terminalDone.containsAll(terminalNodeIds)

        if (shouldFinish) {
            // Set cleanup flag to prevent any new messages from being sent
            cleanupInProgress.set(true)
            logInfo(
                "✅ Terminal [${node.nodeId}] done (${terminalDone.size}/${terminalNodeIds.size})"
            )
            if (cancelled.get()) {
                finishWorkflow(cancelled = true, fromNode = node.nodeId, aggregate = aggregate)
            } else {
                finishWorkflow(success = true)
            }
        } else {
            // Only route children if workflow is not completing
            routeChildren(node, aggregate)

            // Log terminal node progress if applicable
            if (isTerminalNode) {
                logInfo(
                    "✅ Terminal [${node.nodeId}] done (${terminalDone.size}/${terminalNodeIds.size})"
                )
            }
        }
    }

    // ---- Workflow logic ----
    private fun routeChildren(node: Node<INPUT, AGGREGATE, EVENT>, aggregate: AGGREGATE) {
        logInfo(
            "Evaluating edges for [${node.nodeId}] with ${node.children.size} children : ${node.children.map { it.target.nodeId }}"
        )
        node.children.forEach { edge ->
            val childId = edge.target.nodeId

            if (cancelled.get()) {
                logInfo("🛑 Skipping edge [${node.nodeId}] → [$childId] due to cancellation")
                return@forEach
            }
            if (cleanupInProgress.get()) {
                logInfo("🧹 Skipping edge [${node.nodeId}] → [$childId] due to cleanup in progress")
                return@forEach
            }
            if (edge.stopLoopIf?.invoke(aggregate) == true) {
                logInfo("🔁 Loop stop: skipping edge [${node.nodeId}]  → $childId")
                return@forEach
            }
            if (edge.condition?.invoke(aggregate) == false) {
                logInfo("🚫 Condition failed [${node.nodeId}]  → $childId")
                return@forEach
            }

            val needed = if (edge.joinFromAny) 1 else parentCountMap[childId] ?: 1
            val seen =
                completionCount.computeIfAbsent(childId) { AtomicInteger() }.incrementAndGet()

            if (edge.joinFromAny || seen >= needed) {
                completionCount.remove(childId)
                controllerPublisher.publishNodeStartedEvent(childId)
                currentRunningNodes.add(childId)
                send(context.inputNodeAddress(childId), aggregate)
                logInfo(
                    "➡️ Sent FROM [${node.nodeId}] → [$childId] (joinFrom${if (edge.joinFromAny) "ANY" else "ALL"})"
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
            success -> controllerPublisher.publishWorkflowCompletedEvent()
            cancelled ->
                controllerPublisher.publishWorkflowCancelledEvent(
                    cancellationReason.get() ?: "unknown",
                    forced = false,
                    fromNode,
                )
            else -> error("Invalid workflow finish state")
        }
        tidyUp(deployedVerticles)
    }

    private fun handleForceCancellation(reason: String) {
        controllerPublisher.publishWorkflowCancelledEvent(
            reason,
            forced = true,
            currentRunningNodes.firstOrNull(),
        )
        tidyUp(deployedVerticles)
    }

    private fun handleGracefulCancellation(reason: String) {
        logInfo(
            "🕐 Graceful cancellation in progress - current nodes: ${currentRunningNodes.joinToString()}"
        )
    }

    // ---- Deployment & Routing ----
    private suspend fun deployAllNodes(config: JsonObject): VerticleDeployer.DeployedVerticles {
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

    private fun setupRouting() {
        (nodes + listOfNotNull(errorNode)).forEach { node ->
            subscribeVerticleAddress(context.resultNodeAddress(node.nodeId))
            nodeIdToNode[node.nodeId] = node
        }
    }

    // ---- Error handling ----
    private fun handleNodeError(failedNodeId: String, aggregate: AGGREGATE, error: NodeError) {
        logInfo("🚨 Error in node [$failedNodeId]: ${error.errorMessage}")
        controllerPublisher.publishNodeFailedEvent(failedNodeId, error.errorMessage)

        when {
            errorNode != null && !cancelled.get() -> {
                logInfo("🔄 Routing to error node [${errorNode.nodeId}]")
                controllerPublisher.publishNodeStartedEvent(errorNode.nodeId)
                currentRunningNodes.add(errorNode.nodeId)
                send(context.inputNodeAddress(errorNode.nodeId), aggregate)
            }
            cancelled.get() -> {
                logInfo("🛑 Error occurred in cancelled workflow - terminating")
                controllerPublisher.publishWorkflowCancelledEvent(
                    cancellationReason.get() ?: "unknown",
                    forced = false,
                    failedNodeId,
                )
                tidyUp(deployedVerticles)
            }
            else -> {
                logInfo("❌ No error node defined - workflow failed")
                controllerPublisher.publishWorkflowFailedEvent(failedNodeId, error)
                tidyUp(deployedVerticles)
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
    private fun tidyUp(deployedVerticles: VerticleDeployer.DeployedVerticles) {
        logInfo(
            "🎉 Workflow ${context.workflowName} (execution ${context.workflowId}) complete. Cleaning up…"
        )

        // Allow a brief moment for any in-flight messages to be processed
        // before undeploying nodes to prevent "consumer not registered" warnings

        launch{
            deployedVerticles.undeployAll()
            vertx.undeploy(deploymentID)
        }



    }
}
