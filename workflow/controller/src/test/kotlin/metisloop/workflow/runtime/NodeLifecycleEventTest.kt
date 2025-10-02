package metisloop.workflow.runtime

import io.vertx.core.Vertx
import io.vertx.junit5.VertxTestContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.seconds
import metisloop.shared.lib.ext.pack
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.test.VerticleTestCase
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.controller.ext.buildController
import metisloop.workflow.controller.startControllerRequest
import metisloop.workflow.controller.submitInputControllerRequest
import metisloop.workflow.domain.lambda
import metisloop.workflow.domain.verticle.InputNodeVerticle
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.graph.builder.FluentWorkflowBuilder
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestEventKt.inputReceived
import test.metisloop.workflow.flows.TestEventKt.inputRequested
import test.metisloop.workflow.flows.TestEventKt.workflowInitialized
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.TestInputKt.initialisationInput
import test.metisloop.workflow.flows.TestInputKt.inputResponse
import test.metisloop.workflow.flows.testEvent
import test.metisloop.workflow.flows.testInput

class NodeLifecycleEventTest : VerticleTestCase() {

    private val workflowId = "lifecycle-test"
    private val runId = "lifecycle-run-test"
    private val executionId = "lifecycle-123"
    private val eventAddress = "lifecycle.event.address"

    // Track lifecycle events for each node
    private val nodeStartedEvents = ConcurrentHashMap.newKeySet<String>()
    private val nodeCompletedEvents = ConcurrentHashMap.newKeySet<String>()
    private val promptInputId = ConcurrentHashMap<String, String>()
    private val workflowCompleted = AtomicBoolean(false)

    val ctrContext =
        ControllerContext(
            flowName = workflowId,
            runId = runId,
            flowId = executionId,
            controllerAddress = "workflow.controller.$runId",
            eventAddress = eventAddress,
            domain = createDomain(),
            enableStateRecovery = false,
            hibernateEnabled = false,
        )

    override fun createVerticle(context: VertxTestContext): BaseVerticle {
        // Create workflow with multiple node types to test lifecycle events
        val workflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("init-node") { initializeTestWorkflow() }
                .step("processing-node") {
                    lambda<TestAggregate, TestEvent> { aggregate ->
                        println("Processing node executed for user: ${aggregate.userName}")
                        listOf(testEvent {})
                    }
                }
                .prompt("prompt-node") {
                    object : InputNodeVerticle<TestInput, TestAggregate, TestEvent>() {
                        override fun buildInputEvent(aggregate: TestAggregate): TestEvent {
                            return testEvent {
                                this.inputRequested = inputRequested {
                                    this.prompt = "Please provide input for ${aggregate.userName}"
                                }
                            }
                        }

                        override fun handleInputResponse(
                            aggregate: TestAggregate,
                            input: TestInput,
                        ): TestEvent {
                            return testEvent {
                                this.inputReceived = inputReceived {
                                    this.response =
                                        when {
                                            input.hasResponse() -> input.response.prompt
                                            else -> "no-response"
                                        }
                                }
                            }
                        }
                    }
                }
                .step("final-processing-node") {
                    lambda<TestAggregate, TestEvent> { aggregate ->
                        println("Final processing for response: ${aggregate.userResponse}")
                        listOf(testEvent {})
                    }
                }
                .finish("completion-node") {
                    lambda<TestAggregate, TestEvent> { context -> listOf(testEvent {}) }
                }
                .build()

        return workflow.buildController(ctrContext)
    }

    @Test
    fun testEachNodeHasStartedAndCompletedEvents(vertx: Vertx, testCtx: VertxTestContext) {
        val expectedNodes =
            setOf(
                "init-node",
                "processing-node",
                "prompt-node",
                "final-processing-node",
                "completion-node",
            )

        // Set up event listener to capture all lifecycle events
        vertx.eventBus().consumer<ControllerEvent>(eventAddress) { message ->
            val event = message.body()

            when {
                event.lifecycleEvent.hasNodeStarted() -> {
                    val nodeId = event.lifecycleEvent.nodeStarted.nodeId
                    nodeStartedEvents.add(nodeId)
                    println("✅ Node started: $nodeId")
                }
                event.lifecycleEvent.hasNodeCompleted() -> {
                    val nodeId = event.lifecycleEvent.nodeCompleted.nodeId
                    nodeCompletedEvents.add(nodeId)
                    println("✅ Node completed: $nodeId")
                }
                event.lifecycleEvent.hasNodeInputRequested() -> {
                    val nodeId = event.lifecycleEvent.nodeInputRequested.nodeId
                    val inputId = event.lifecycleEvent.nodeInputRequested.inputId
                    promptInputId[nodeId] = inputId
                    println("🔔 Input requested for node: $nodeId with inputId: $inputId")

                    // Auto-respond to prompt to complete the workflow
                    vertx.setTimer(100) {
                        vertx
                            .eventBus()
                            .send(
                                ctrContext.controllerAddress,
                                submitInputControllerRequest {
                                    this.inputId = inputId
                                    this.input =
                                        testInput {
                                                this.response = inputResponse {
                                                    this.prompt = "Automated test response"
                                                }
                                            }
                                            .pack()
                                },
                            )
                        println("📤 Submitted response for inputId: $inputId")
                    }
                }
                event.lifecycleEvent.hasFlowCompleted() -> {
                    workflowCompleted.set(true)
                    println("🎉 Workflow completed")
                }
            }
        }

        // Start the workflow
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                startControllerRequest {
                    this.input =
                        testInput {
                                this.initialisation = initialisationInput { this.name = "TestUser" }
                            }
                            .pack()
                },
            )

        // Wait for workflow to complete
        assertWithRetry(10.seconds) {
            assertTrue(workflowCompleted.get(), "Workflow should have completed")
        }

        // Validate that all expected nodes have both started and completed events
        assertWithRetry(2.seconds) {
            expectedNodes.forEach { nodeId ->
                assertTrue(
                    nodeStartedEvents.contains(nodeId),
                    "Node '$nodeId' should have a started event. Started events: $nodeStartedEvents",
                )
                assertTrue(
                    nodeCompletedEvents.contains(nodeId),
                    "Node '$nodeId' should have a completed event. Completed events: $nodeCompletedEvents",
                )
            }
        }

        // Additional validation: ensure no extra events
        assertTrue(
            nodeStartedEvents == expectedNodes,
            "Started events should match expected nodes. Expected: $expectedNodes, Actual: $nodeStartedEvents",
        )
        assertTrue(
            nodeCompletedEvents == expectedNodes,
            "Completed events should match expected nodes. Expected: $expectedNodes, Actual: $nodeCompletedEvents",
        )

        println("✅ All nodes have proper lifecycle events: $expectedNodes")
        testCtx.completeNow()
    }

    private fun initializeTestWorkflow() =
        object : StartNodeVerticle<TestInput, TestEvent>() {
            override fun onStart(input: TestInput): List<TestEvent> {
                return listOf(
                    testEvent {
                        this.workflowInitialized = workflowInitialized {
                            this.name =
                                when {
                                    input.hasInitialisation() -> input.initialisation.name
                                    else -> "Unknown"
                                }
                        }
                    }
                )
            }
        }
}
