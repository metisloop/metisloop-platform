package metisloop.workflow.runtime

import com.google.protobuf.Timestamp
import io.vertx.core.Vertx
import io.vertx.junit5.VertxTestContext
import java.time.OffsetDateTime
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration.Companion.seconds
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.ext.pack
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.test.VerticleTestCase
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.controller.controllerStateRecoveryCompleted
import metisloop.workflow.controller.ext.buildController
import metisloop.workflow.controller.submitInputControllerRequest
import metisloop.workflow.domain.lambda
import metisloop.workflow.domain.lifecycleEvent
import metisloop.workflow.domain.nodeCompleted
import metisloop.workflow.domain.nodeInputRequested
import metisloop.workflow.domain.nodeStarted
import metisloop.workflow.domain.verticle.InputNodeVerticle
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.graph.builder.FluentWorkflowBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestEventKt.inputReceived
import test.metisloop.workflow.flows.TestEventKt.inputRequested
import test.metisloop.workflow.flows.TestEventKt.workflowInitialized
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.TestInputKt.inputResponse
import test.metisloop.workflow.flows.testEvent
import test.metisloop.workflow.flows.testInput

class StateRecoveryWithInputTest : VerticleTestCase() {

    private val workflowId = "state-recovery-test"
    private val runId = "recovery-run-test"
    private val executionId = "recovery-123"
    private val eventAddress = "recovery.event.address"

    // Test state tracking
    private val flowRecoveredReceived = AtomicBoolean(false)
    private val inputReceivedAfterRecovery = AtomicBoolean(false)
    private val finalStepExecuted = AtomicBoolean(false)
    private val capturedInputId = AtomicReference<String>()
    private val capturedUserName = AtomicReference<String>()

    // Input ID that will be used for state replay
    private val testInputId = "test-input-123"

    val ctrContext =
        ControllerContext(
            flowId = executionId,
            runId = runId,
            flowName = workflowId,
            controllerAddress = "workflow.controller.$runId",
            eventAddress = eventAddress,
            domain = createDomain(),
            enableStateRecovery = true, // Enable state recovery
        )

    override fun createVerticle(context: VertxTestContext): BaseVerticle {
        // Create workflow with input node
        val workflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("init") { initializeTestWorkflow() }
                .prompt("request-user-input") {
                    object : InputNodeVerticle<TestInput, TestAggregate, TestEvent>() {
                        override fun buildInputEvent(aggregate: TestAggregate): TestEvent {
                            return testEvent {
                                this.inputRequested = inputRequested {
                                    this.prompt =
                                        "Please enter your response for ${aggregate.userName}"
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
                                            else -> "unknown"
                                        }
                                }
                            }
                        }
                    }
                }
                .step("final-step") {
                    lambda<TestAggregate, TestEvent> { aggregate ->
                        finalStepExecuted.set(true)
                        capturedUserName.set(aggregate.userName)
                        println(
                            "Final step executed with user: ${aggregate.userName}, response: ${aggregate.userResponse}"
                        )
                        listOf(testEvent {})
                    }
                }
                .finish("input-completed") {
                    lambda<TestAggregate, TestEvent> { context -> listOf(testEvent {}) }
                }
                .build()

        return workflow.buildController(ctrContext)
    }

    @Test
    fun testStateRecoveryWithPendingInput(vertx: Vertx, testCtx: VertxTestContext) {
        // Set up event listener to track recovery and input events
        vertx.eventBus().consumer<ControllerEvent>(eventAddress) { message ->
            val event = message.body()
            when {
                event.lifecycleEvent.hasFlowRecovered() -> {
                    flowRecoveredReceived.set(true)
                    println("✅ FlowRecovered event received")

                    // After recovery is complete, submit the pending input
                    vertx.setTimer(200) {
                        vertx
                            .eventBus()
                            .send(
                                ctrContext.controllerAddress,
                                submitInputControllerRequest {
                                    this.inputId = testInputId
                                    this.input =
                                        testInput {
                                                this.response = inputResponse {
                                                    this.prompt = "Response after recovery"
                                                }
                                            }
                                            .pack()
                                },
                            )
                        println("📤 Submitted input after recovery with ID: $testInputId")
                    }
                }
                event.lifecycleEvent.hasNodeInputReceived() -> {
                    inputReceivedAfterRecovery.set(true)
                    println("✅ Input received after recovery")
                }
            }
        }

        // Step 1: Replay state events to rebuild the controller state
        println("🔄 Starting state replay...")

        val timestamp = OffsetDateTime.now().asProtoTimestamp()
        var sequenceNum = 0

        // Event 1: FlowStarted
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                createControllerEvent(timestamp, ++sequenceNum) {
                    it.lifecycleEvent = lifecycleEvent {
                        flowStarted = metisloop.workflow.domain.flowStarted {}
                    }
                },
            )

        // Event 2: NodeStarted (init node)
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                createControllerEvent(timestamp, ++sequenceNum) {
                    it.lifecycleEvent = lifecycleEvent {
                        nodeStarted = nodeStarted { nodeId = "init" }
                    }
                },
            )

        // Event 3: Flow event (WorkflowInitialized)
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                createControllerEvent(timestamp, ++sequenceNum) {
                    it.flowEvent =
                        testEvent {
                                workflowInitialized = workflowInitialized { name = "RecoveredUser" }
                            }
                            .pack()
                },
            )

        // Event 4: NodeCompleted (init node)
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                createControllerEvent(timestamp, ++sequenceNum) {
                    it.lifecycleEvent = lifecycleEvent {
                        nodeCompleted = nodeCompleted {
                            nodeId = "init"
                            stepNumber = 1
                        }
                    }
                },
            )

        // Event 5: NodeStarted (input node)
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                createControllerEvent(timestamp, ++sequenceNum) {
                    it.lifecycleEvent = lifecycleEvent {
                        nodeStarted = nodeStarted { nodeId = "request-user-input" }
                    }
                },
            )

        // Event 6: NodeInputRequested (with flow events)
        val inputRequestEvent = testEvent {
            inputRequested = inputRequested { prompt = "Please enter your response" }
        }

        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                createControllerEvent(timestamp, ++sequenceNum) {
                    it.lifecycleEvent = lifecycleEvent {
                        nodeInputRequested = nodeInputRequested {
                            nodeId = "request-user-input"
                            inputId = testInputId
                            flowEvents.add(inputRequestEvent.pack())
                        }
                    }
                },
            )

        println("🔄 State replay complete, waiting before sending recovery completion...")

        // Step 2: Send ControllerStateRecoveryCompleted to trigger deployment and publish
        // FlowRecovered
        vertx.setTimer(500) {
            println("📤 Sending ControllerStateRecoveryCompleted")
            vertx.eventBus().send(ctrContext.controllerAddress, controllerStateRecoveryCompleted {})
        }

        // Step 3: Wait for FlowRecovered event
        assertWithRetry(10.seconds) {
            assertTrue(flowRecoveredReceived.get(), "FlowRecovered event should be published")
        }

        // Step 4: Wait for input to be received after recovery
        assertWithRetry(10.seconds) {
            assertTrue(inputReceivedAfterRecovery.get(), "Input should be received after recovery")
        }

        // Step 5: Wait for final step to execute with correct recovered state
        assertWithRetry(10.seconds) {
            assertTrue(finalStepExecuted.get(), "Final step should execute")
            assertEquals(
                "RecoveredUser",
                capturedUserName.get(),
                "Should have recovered user name from replayed state",
            )
        }

        println("✅ State recovery test completed successfully")
        testCtx.completeNow()
    }

    private fun createControllerEvent(
        timestamp: Timestamp,
        sequenceNum: Int,
        enrich: (ControllerEvent.Builder) -> Unit,
    ): ControllerEvent {
        val builder =
            ControllerEvent.newBuilder()
                .setFlowName(ctrContext.flowName)
                .setFlowId(ctrContext.flowId)
                .setRunId(ctrContext.runId)
                .setSequenceNumber(sequenceNum)
                .setTimestamp(timestamp)
        enrich(builder)
        return builder.build()
    }

    private fun initializeTestWorkflow() =
        object : StartNodeVerticle<TestInput, TestEvent>() {
            override fun onStart(input: TestInput): List<TestEvent> {
                // This should NOT be called during recovery - only during initial start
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
