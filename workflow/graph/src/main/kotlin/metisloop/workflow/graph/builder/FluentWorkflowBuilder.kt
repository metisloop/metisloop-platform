package metisloop.workflow.graph.builder

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.verticle.PromptNodeVerticle
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.graph.Edge
import metisloop.workflow.graph.EdgeType
import metisloop.workflow.graph.Node
import metisloop.workflow.graph.WorkflowGraph

/**
 * Fluent API Workflow Builder for creating reactive workflow graphs with method chaining.
 *
 * This builder provides a fluent interface for defining complex workflows with the following
 * features:
 *
 * ## Core Components
 * - **start()**: Entry point that processes the initial workflow input
 * - **step()**: Sequential processing steps that operate on aggregate state
 * - **loop() until**: Repeating logic with conditional exit
 * - **route()**: Conditional branching with convergence
 * - **parallel()**: Concurrent execution blocks
 * - **finish()**: Terminal steps that complete workflow execution
 * - **onError()**: Error handling and recovery
 *
 * ## Fluent API Example
 *
 * ```kotlin
 * WorkflowBuilder<OrderInput, OrderAggregate, OrderEvent>()
 *   .start("initialize-order") { steps.initializeOrder }
 *   .step("validate-order") { steps.validateOrder }
 *   .step("check-inventory") { steps.checkInventory }
 *   .parallel("payment-and-shipping") { parallel ->
 *     parallel
 *       .step("process-payment") { steps.processPayment }
 *       .step("calculate-shipping") { steps.calculateShipping }
 *       .step("reserve-inventory") { steps.reserveInventory }
 *   }
 *   .route({ it.paymentMethod == "CREDIT_CARD" }) { route ->
 *     route.step("verify-credit-card") { steps.verifyCreditCard }
 *   }
 *   .route({ it.paymentMethod == "PAYPAL" }) { route ->
 *     route.step("redirect-paypal") { steps.redirectPaypal }
 *   }
 *   .route { route -> // Default route
 *     route.step("handle-other-payment") { steps.handleOtherPayment }
 *   }
 *   .whileTrue({ !it.allItemsProcessed() }) { loop ->
 *     loop
 *       .step("pick-next-item") { steps.pickNextItem }
 *       .step("package-item") { steps.packageItem }
 *       .route({ it.needsQualityCheck() }) { route ->
 *         route.step("perform-quality-check") { steps.performQualityCheck }
 *       }
 *       .route { route ->
 *         route.step("skip-quality-check") { steps.skipQualityCheck }
 *       }
 *   }
 *   .step("generate-shipping-label") { steps.generateShippingLabel }
 *   .step("send-confirmation-email") { steps.sendConfirmationEmail }
 *   .finish("complete-order") { steps.completeOrder }
 *   .onError("handle-order-error") { steps.handleOrderError }
 *   .build()
 * ```
 *
 * ## Architecture Notes
 * - Built on Vert.x reactive principles with non-blocking execution
 * - Supports event sourcing with aggregate state management
 * - Each step operates on immutable aggregate state and generates events
 * - Workflows are compiled into executable graphs with proper edge connections
 * - Automatic handling of complex flow control (loops, routing convergence, parallel joins)
 */
class FluentWorkflowBuilder<
    INPUT : GeneratedMessage,
    AGGREGATE : GeneratedMessage,
    EVENT : GeneratedMessage,
> :
    WorkflowBuilderStart<INPUT, AGGREGATE, EVENT>,
    WorkflowBuilderActive<INPUT, AGGREGATE, EVENT>,
    WorkflowBuilderFinish<INPUT, AGGREGATE, EVENT> {
    internal val nodeMap = mutableMapOf<String, Node<INPUT, AGGREGATE, EVENT>>()
    internal var errorNode: Node<INPUT, AGGREGATE, EVENT>? = null
    internal var firstNode: Node<INPUT, AGGREGATE, EVENT>? = null
    internal var lastNode: Node<INPUT, AGGREGATE, EVENT>? = null
    internal var exitCondition: ((AGGREGATE) -> Boolean)? = null
    internal val pendingLoopExitNodes = mutableListOf<Node<INPUT, AGGREGATE, EVENT>>()
    internal val finishNodes = mutableListOf<String>()
    private var isInitialized = false

    // Track route end nodes for convergence
    private val pendingRouteEndNodes = mutableListOf<Node<INPUT, AGGREGATE, EVENT>>()
    private var routeSourceNode: Node<INPUT, AGGREGATE, EVENT>? = null

    /**
     * Defines the start step that receives the initial workflow input. Every workflow must have
     * exactly one start step that processes the initial INPUT message. This step is automatically
     * executed first when the workflow starts.
     *
     * Example usage:
     * ```
     * builder.start("initialize-workflow") { steps.initializeWorkflow }
     * ```
     *
     * @param nodeId Unique identifier for this start node
     * @param action Factory function that creates the StartNodeVerticle to handle the input
     * @return This builder for method chaining
     */
    override fun start(
        nodeId: String,
        action: () -> StartNodeVerticle<INPUT, EVENT>,
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT> {
        require(!isInitialized) { "Workflow already initialized" }
        require(firstNode == null) { "Cannot call start() after steps have been added" }

        val node = nodeMap.getOrPut(nodeId) { Node(nodeId, action) }
        firstNode = node
        lastNode = node
        isInitialized = true

        return this
    }

    /**
     * Defines a processing step that operates on the workflow aggregate state. Steps are executed
     * sequentially unless they are part of parallel blocks or routing branches. Each step receives
     * the current aggregate state and can generate events that modify the state.
     *
     * Example usage:
     * ```
     * builder.step("process-data") { steps.processData }
     * ```
     *
     * @param nodeId Unique identifier for this step node
     * @param action Factory function that creates the StepNodeVerticle to execute the step logic
     * @return This builder for method chaining
     */
    override fun step(
        nodeId: String,
        retries: Int,
        action: () -> StepNodeVerticle<AGGREGATE, EVENT>,
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT> {
        require(isInitialized) {
            "Workflow must be started first. Call start() before adding steps."
        }

        val node =
            nodeMap.getOrPut(nodeId) { Node(nodeId = nodeId, verticle = action, retries = retries) }

        // Connect all pending loop exit nodes to this step
        if (pendingLoopExitNodes.isNotEmpty()) {
            pendingLoopExitNodes.forEach { exitNode ->
                exitNode.children +=
                    Edge(node, condition = exitCondition, joinFromAny = exitCondition != null)
            }
            pendingLoopExitNodes.clear()
        }
        // Connect all pending route end nodes to this step (for route convergence)
        else if (pendingRouteEndNodes.isNotEmpty()) {
            pendingRouteEndNodes.forEach { routeEndNode ->
                routeEndNode.children +=
                    Edge(node, joinFromAny = true) // Routes converge with joinFromAny = true
            }
            pendingRouteEndNodes.clear()
            routeSourceNode = null // Reset route source
        } else {
            // Normal connection from lastNode to this step
            lastNode?.let { last ->
                last.children +=
                    Edge(node, condition = exitCondition, joinFromAny = exitCondition != null)
            }
        }

        lastNode = node
        exitCondition = null // Reset the exit condition after use

        return this
    }

    /**
     * Defines a prompt step that can request user input during workflow execution. This step will
     * pause workflow execution and wait for external input via the SubmitResponseInput API.
     *
     * Example usage:
     * ```
     * builder.prompt("request-user-input") { steps.requestUserInput }
     * ```
     *
     * @param nodeId Unique identifier for this prompt node
     * @param action Factory function that creates the PromptNodeVerticle to handle input requests
     * @return This builder for method chaining
     */
    override fun prompt(
        nodeId: String,
        action: () -> PromptNodeVerticle<INPUT, AGGREGATE, EVENT>,
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT> {
        require(isInitialized) {
            "Workflow must be started first. Call start() before adding input steps."
        }

        val node = nodeMap.getOrPut(nodeId) { Node(nodeId, action) }

        // Connect all pending loop exit nodes to this step
        if (pendingLoopExitNodes.isNotEmpty()) {
            pendingLoopExitNodes.forEach { exitNode ->
                exitNode.children +=
                    Edge(node, condition = exitCondition, joinFromAny = exitCondition != null)
            }
            pendingLoopExitNodes.clear()
        }
        // Connect all pending route end nodes to this step (for route convergence)
        else if (pendingRouteEndNodes.isNotEmpty()) {
            pendingRouteEndNodes.forEach { routeEndNode ->
                routeEndNode.children +=
                    Edge(node, joinFromAny = true) // Routes converge with joinFromAny = true
            }
            pendingRouteEndNodes.clear()
            routeSourceNode = null // Reset route source
        } else {
            // Normal connection from lastNode to this step
            lastNode?.let { last ->
                last.children +=
                    Edge(node, condition = exitCondition, joinFromAny = exitCondition != null)
            }
        }

        lastNode = node
        exitCondition = null // Reset the exit condition after use

        return this
    }

    /**
     * Creates a loop that repeats a sequence of steps while a specified condition is true. The loop
     * body is defined using the fluent builder pattern and can contain steps, routing, and nested
     * structures.
     *
     * Example usage:
     * ```
     * builder.whileTrue({ !it.allItemsProcessed() }) { loop ->
     *   loop
     *     .step("fetch-next-item") { steps.fetchNextItem }
     *     .step("process-item") { steps.processItem }
     *     .step("validate-result") { steps.validateResult }
     *     .route({ it.hasError() }) { route ->
     *       route.step("handle-error") { steps.handleError }
     *     }
     *     .route { route ->
     *       route.step("continue") { steps.continueProcessing }
     *     }
     * }
     * ```
     *
     * @param continueCondition Function that evaluates the aggregate to determine if the loop
     *   should continue
     * @param build Fluent builder function that defines the loop body
     * @return This builder for method chaining
     */
    override fun whileTrue(
        continueCondition: (AGGREGATE) -> Boolean,
        build:
            (FluentLoopBuilder<INPUT, AGGREGATE, EVENT>) -> FluentLoopBuilder<
                    INPUT,
                    AGGREGATE,
                    EVENT,
                >,
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT> {
        require(isInitialized) {
            "Workflow must be started first. Call start() before adding loops."
        }

        // Convert continueCondition to exitCondition for internal use
        val exitCondition: (AGGREGATE) -> Boolean = { !continueCondition(it) }

        val loopBuilder = FluentLoopBuilder<INPUT, AGGREGATE, EVENT>(this, exitCondition)
        build(loopBuilder)

        lastNode?.let { last ->
            loopBuilder.startNode?.let { startNode ->
                // FIX: Add condition check BEFORE entering loop body
                // Only enter loop if continueCondition is true
                last.children += Edge(startNode, condition = continueCondition)
            }

            // FIX: Add the parent lastNode as a potential exit point
            // This allows workflow to bypass the loop when condition is false
            pendingLoopExitNodes.add(last)
        }

        // Collect all exit nodes for loop-back
        val allEndNodes = mutableListOf<Node<INPUT, AGGREGATE, EVENT>>()

        // Add the loop builder's last node if not null
        loopBuilder.lastNode?.let { allEndNodes.add(it) }

        // Add any pending route end nodes
        allEndNodes.addAll(loopBuilder.pendingRouteEndNodes)

        // CRITICAL: If there's a nested loop at the end (loopExitPoints still set),
        // add all its exit points so the parent loop can loop back from them
        loopBuilder.loopExitPoints?.let { nestedExits ->
            allEndNodes.addAll(nestedExits.normalExits)
            allEndNodes.addAll(nestedExits.bypassExits)
        }

        // Create loop-backs from ALL exit nodes
        allEndNodes.forEach { endNode ->
            loopBuilder.startNode?.let { start ->
                endNode.children +=
                    Edge(
                        start,
                        stopLoopIf = exitCondition,
                        joinFromAny = true,
                        edgeType = EdgeType.LOOP_BACK,
                    )
            }
        }

        // Add all exit nodes to pending for next step after parent loop
        pendingLoopExitNodes.addAll(allEndNodes)
        this.exitCondition = exitCondition

        // Clear lastNode since we're using pendingLoopExitNodes
        lastNode = null

        return this
    }

    /**
     * Creates a parallel execution block where all steps within the block execute concurrently. A
     * join node is automatically created to wait for all parallel steps to complete before
     * continuing.
     *
     * Example usage:
     * ```
     * builder.parallel("fetch-data") { parallel ->
     *   parallel
     *     .step("fetch-user-data") { steps.fetchUserData }
     *     .step("fetch-preferences") { steps.fetchPreferences }
     *     .step("fetch-settings") { steps.fetchSettings }
     * }
     * ```
     *
     * @param parallelId Unique identifier for this parallel block
     * @param build Fluent builder function that defines the parallel steps
     * @return This builder for method chaining
     */
    override fun parallel(
        build:
            (FluentParallelBuilder<INPUT, AGGREGATE, EVENT>) -> FluentParallelBuilder<
                    INPUT,
                    AGGREGATE,
                    EVENT,
                >
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT> {
        require(isInitialized) {
            "Workflow must be started first. Call start() before adding parallel blocks."
        }

        val parallelBuilder = FluentParallelBuilder<INPUT, AGGREGATE, EVENT>(this)
        build(parallelBuilder)
        parallelBuilder.build()

        return this
    }

    /**
     * Defines a conditional route that executes when the specified condition is true. Routes can be
     * used directly and will automatically converge to a join point for subsequent steps.
     *
     * Example usage:
     * ```
     * builder
     *   .route({ it.hasCurrentStepFailed() }) { route ->
     *     route.step("handle-failure") { steps.handleFailure }
     *   }
     *   .route({ it.needsMoreProcessing() }) { route ->
     *     route.step("additional-processing") { steps.additionalProcessing }
     *   }
     *   .route { route -> // Default route
     *     route.step("standard-processing") { steps.standardProcessing }
     *   }
     *   .step("continue-workflow") { steps.continueWorkflow } // This will join all routes
     * ```
     *
     * @param condition Function that evaluates the aggregate to determine if this route should
     *   execute
     * @param build Fluent builder function that defines the steps in this route
     * @return This builder for method chaining
     */
    override fun route(
        condition: (AGGREGATE) -> Boolean,
        build:
            (FluentRouteBuilder<INPUT, AGGREGATE, EVENT>) -> FluentRouteBuilder<
                    INPUT,
                    AGGREGATE,
                    EVENT,
                >,
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT> {
        require(isInitialized) {
            "Workflow must be started first. Call start() before adding routes."
        }

        val routeBuilder =
            FluentRouteBuilder<INPUT, AGGREGATE, EVENT>("route-${nodeMap.size}", this)
        build(routeBuilder)

        // Determine the source node for the route
        when {
            pendingLoopExitNodes.isNotEmpty() -> {
                // Connect from loop exit nodes
                pendingLoopExitNodes.forEach { exitNode ->
                    routeBuilder.startNode?.let { startNode ->
                        exitNode.children +=
                            Edge(
                                startNode,
                                condition = condition,
                                joinFromAny = exitCondition != null,
                            )
                    }
                }
                if (routeSourceNode == null) routeSourceNode = pendingLoopExitNodes.first()
                pendingLoopExitNodes.clear()
            }
            else -> {
                // Connect from current lastNode
                lastNode?.let { last ->
                    routeBuilder.startNode?.let { startNode ->
                        last.children +=
                            Edge(
                                startNode,
                                condition = condition,
                                joinFromAny = exitCondition != null,
                            )
                    }
                    if (routeSourceNode == null) routeSourceNode = last
                }
            }
        }

        // Add the route end node to pending route end nodes for convergence
        routeBuilder.lastNode?.let { pendingRouteEndNodes.add(it) }

        // Don't update lastNode immediately - wait for convergence
        exitCondition = null

        return this
    }

    /**
     * Defines a terminal finish step that signals the end of a workflow execution path. Every
     * workflow must have at least one finish step to properly terminate execution. Multiple finish
     * steps can be defined for different end states (success, failure, different outcomes).
     *
     * Example usage:
     * ```
     * builder.finish("workflow-successful") { steps.finishSuccess }
     * builder.finish("workflow-failed") { steps.finishFailure }
     * ```
     *
     * @param nodeId Unique identifier for the finish node
     * @param action Factory function that creates the StepNodeVerticle for finish logic
     * @return This builder for method chaining
     */
    override fun finish(
        nodeId: String,
        action: () -> StepNodeVerticle<AGGREGATE, EVENT>,
    ): WorkflowBuilderFinish<INPUT, AGGREGATE, EVENT> {
        require(isInitialized) {
            "Workflow must be started first. Call start() before adding finish steps."
        }

        val node = nodeMap.getOrPut(nodeId) { Node(nodeId, action) }
        finishNodes.add(nodeId)

        // Connect all pending loop exit nodes to this finish step
        if (pendingLoopExitNodes.isNotEmpty()) {
            pendingLoopExitNodes.forEach { exitNode ->
                exitNode.children +=
                    Edge(node, condition = exitCondition, joinFromAny = exitCondition != null)
            }
            pendingLoopExitNodes.clear()
        }
        // Connect all pending route end nodes to this finish step (for route convergence)
        else if (pendingRouteEndNodes.isNotEmpty()) {
            pendingRouteEndNodes.forEach { routeEndNode ->
                routeEndNode.children +=
                    Edge(node, joinFromAny = true) // Routes converge with joinFromAny = true
            }
            pendingRouteEndNodes.clear()
            routeSourceNode = null // Reset route source
        } else {
            // Normal connection from lastNode to this finish step
            lastNode?.let { last ->
                last.children +=
                    Edge(node, condition = exitCondition, joinFromAny = exitCondition != null)
            }
        }

        // Finish steps are terminal - they don't update lastNode
        exitCondition = null // Reset the exit condition after use

        return this
    }

    /**
     * Defines an error handling step that is executed when any step in the workflow fails. Only one
     * error handler can be defined per workflow. When a step throws an exception, the workflow will
     * transition to this error node for cleanup and error processing.
     *
     * Example usage:
     * ```
     * builder.onError("handle-workflow-error") { steps.handleError }
     * ```
     *
     * @param nodeId Unique identifier for the error handling node
     * @param verticle Factory function that creates the error handling StepNodeVerticle
     * @return This builder for method chaining
     */
    override fun onError(
        nodeId: String,
        verticle: () -> StepNodeVerticle<AGGREGATE, EVENT>,
    ): WorkflowBuilderActive<INPUT, AGGREGATE, EVENT> {
        require(errorNode == null) { "Error node already defined" }
        errorNode = Node(nodeId, verticle)
        return this
    }

    /**
     * Builds the final workflow graph from the defined steps and connections.
     *
     * @return WorkflowGraph ready for execution
     */
    override fun build(): WorkflowGraph<INPUT, AGGREGATE, EVENT> {
        require(finishNodes.isNotEmpty()) {
            "Workflow must have at least one finish() step to properly terminate execution. " +
                "Add finish(\"completion-id\") { steps.finishWorkflow } to your workflow definition."
        }

        val allNodes = nodeMap.values.toList()
        return WorkflowGraph(allNodes, errorNode)
    }
}
