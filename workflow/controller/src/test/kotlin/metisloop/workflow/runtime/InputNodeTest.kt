package metisloop.workflow.runtime

import io.vertx.core.Vertx
import io.vertx.junit5.VertxTestContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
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

class InputNodeTest : VerticleTestCase() {

    private val workflowId = "input-test"
    private val runId = "input-run-test"
    private val executionId = "input-123"
    private val eventAddress = "input.event.address"

    // Test state tracking
    private val workflowInitialized = AtomicBoolean(false)
    private val inputRequested = AtomicBoolean(false)
    private val inputReceived = AtomicBoolean(false)
    private val finalStepExecuted = AtomicBoolean(false)
    private val capturedInputId = AtomicReference<String>()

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
                        println("Final step executed with user response: ${aggregate.userResponse}")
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
    fun testInputNodeWorkflow(vertx: Vertx, testCtx: VertxTestContext) {
        // Set up event listener to capture workflow events and auto-respond to input requests
        vertx.eventBus().consumer<ControllerEvent>(eventAddress) { message ->
            val event = message.body()
            when {
                event.lifecycleEvent.hasNodeInputRequested() -> {
                    inputRequested.set(true)
                    val inputId = event.lifecycleEvent.nodeInputRequested.inputId
                    capturedInputId.set(inputId)
                    println("🔔 Captured input request with ID: $inputId")

                    // Automatically submit response input to complete the test flow
                    vertx.setTimer(100) { // Small delay to ensure proper event ordering
                        vertx
                            .eventBus()
                            .send(
                                ctrContext.controllerAddress,
                                submitInputControllerRequest {
                                    this.inputId = inputId
                                    this.input =
                                        testInput {
                                                this.response = inputResponse {
                                                    this.prompt = "My automated test response"
                                                }
                                            }
                                            .pack()
                                },
                            )
                        println("📤 Submitted response input with ID: $inputId")
                    }
                }
                event.lifecycleEvent.hasNodeInputReceived() -> {
                    inputReceived.set(true)
                    println("✅ Input received event captured")
                }
            }
        }

        // Start the workflow with initialization input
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

        // Wait for workflow to initialize
        assertWithRetry(5.seconds) {
            assertTrue(workflowInitialized.get(), "Workflow should have been initialized")
        }
        println("🔧 Workflow initialized successfully")

        // Wait for input to be requested
        assertWithRetry(5.seconds) {
            assertTrue(inputRequested.get(), "Input should have been requested")
            assertTrue(capturedInputId.get() != null, "Input ID should have been captured")
        }

        // Wait for input to be received
        assertWithRetry(10.seconds) {
            assertTrue(inputReceived.get(), "Input received event should have been published")
        }

        // Wait for final step to execute, confirming input response was properly processed by the
        // node
        assertWithRetry(5.seconds) {
            assertTrue(
                finalStepExecuted.get(),
                "Final step should execute after input response is processed",
            )
        }

        testCtx.completeNow()
    }

    private fun initializeTestWorkflow() =
        object : StartNodeVerticle<TestInput, TestEvent>() {
            override fun onStart(input: TestInput): List<TestEvent> {
                workflowInitialized.set(true)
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
