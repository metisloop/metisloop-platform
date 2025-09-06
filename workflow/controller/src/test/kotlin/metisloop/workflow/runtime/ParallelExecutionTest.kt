package metisloop.workflow.runtime

import io.vertx.core.Vertx
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import io.vertx.junit5.VertxTestContext
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import metisloop.shared.api.ext.pack
import metisloop.shared.lib.ext.get
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.test.VerticleTestCase
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.controller.startControllerRequest
import metisloop.workflow.graph.SimpleServiceProvider
import metisloop.workflow.graph.buildWorkflow
import metisloop.workflow.graph.lambda
import metisloop.workflow.graph.toController
import metisloop.workflow.graph.verticle.StartNodeVerticle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.testEvent
import test.metisloop.workflow.flows.testInput

class ParallelExecutionTest : VerticleTestCase() {

    private val workflowId = "parallel-test-workflow"
    private val runId = "parallel-test-run-id"
    private val executionId = "parallel-1234"
    private val stepCounter = AtomicInteger(0)
    private val parallelStep1Executed = AtomicBoolean(false)
    private val parallelStep2Executed = AtomicBoolean(false)
    private val parallelStep3Executed = AtomicBoolean(false)
    private val finalStepExecuted = AtomicBoolean(false)
    private val eventAddress = "parallel.event.address"
    private val executionOrder = CopyOnWriteArrayList<String>()

    val ctrContext =
        ControllerContext.create(
            workflowName = workflowId,
            runId = runId,
            workflowId = executionId,
            eventAddress = eventAddress,
            codec = createDomain(),
            serviceProvider = SimpleServiceProvider(),
        )

    override fun createVerticle(context: VertxTestContext): BaseVerticle {

        val workflow =
            buildWorkflow<TestInput, TestAggregate, TestEvent>()
                .start("init") { initializeParallelTestWorkflow() }
                .step("before-parallel") {
                    trackingVerticle("before-parallel", stepCounter, executionOrder)
                }
                .parallel { parallel ->
                    parallel
                        .step("parallel-step-1") {
                            parallelTrackingVerticle(
                                "parallel-step-1",
                                parallelStep1Executed,
                                executionOrder,
                            )
                        }
                        .step("parallel-step-2") {
                            parallelTrackingVerticle(
                                "parallel-step-2",
                                parallelStep2Executed,
                                executionOrder,
                            )
                        }
                        .step("parallel-step-3") {
                            parallelTrackingVerticle(
                                "parallel-step-3",
                                parallelStep3Executed,
                                executionOrder,
                            )
                        }
                }
                .step("after-parallel") {
                    finalTrackingVerticle("after-parallel", finalStepExecuted, executionOrder)
                }
                .finish("parallel-completed") {
                    lambda<TestAggregate, TestEvent> { context -> listOf(testEvent {}) }
                }
                .build()

        return workflow.toController(ctrContext)
    }

    @Test
    fun testParallelExecution(vertx: Vertx, testCtx: VertxTestContext) {

        val captured = CopyOnWriteArrayList<ControllerEvent>()

        vertx.deployVerticle(ParallelEventVerticle(eventAddress, captured)).get()
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                startControllerRequest { this.input = testInput {}.pack() },
            )

        assertWithRetry(10.seconds) {
            // Verify all parallel steps executed
            assertTrue(parallelStep1Executed.get(), "Parallel step 1 should execute")
            assertTrue(parallelStep2Executed.get(), "Parallel step 2 should execute")
            assertTrue(parallelStep3Executed.get(), "Parallel step 3 should execute")
            assertTrue(
                finalStepExecuted.get(),
                "Final step should execute after parallel completion",
            )

            // Verify execution order: before-parallel should run first, after-parallel should run
            // last
            val orderList = executionOrder.toList()
            assertTrue(orderList.isNotEmpty(), "Execution order should be tracked")
            assertEquals(
                "before-parallel",
                orderList.first(),
                "before-parallel should execute first",
            )
            assertEquals("after-parallel", orderList.last(), "after-parallel should execute last")

            // Verify all three parallel steps are between before and after
            val parallelSteps = orderList.drop(1).dropLast(1)
            assertEquals(3, parallelSteps.size, "Should have 3 parallel steps")
            assertTrue(parallelSteps.contains("parallel-step-1"), "Should contain parallel-step-1")
            assertTrue(parallelSteps.contains("parallel-step-2"), "Should contain parallel-step-2")
            assertTrue(parallelSteps.contains("parallel-step-3"), "Should contain parallel-step-3")

            // Verify workflow events
            assertTrue(captured.isNotEmpty(), "Should capture workflow events")
            assertTrue(
                captured.first().lifecycleEvent.hasFlowStarted(),
                "First event must be FlowStarted",
            )
            assertTrue(
                captured.last().lifecycleEvent.hasFlowCompleted(),
                "Last event must be FlowCompleted",
            )

            // Verify we have the expected number of node events
            // 1 init + 1 before + 3 parallel + 1 after = 6 nodes total
            val nodeStartedCount = captured.count { it.lifecycleEvent.hasNodeStarted() }
            val nodeCompletedCount = captured.count { it.lifecycleEvent.hasNodeCompleted() }
            assertTrue(nodeStartedCount >= 6, "Should have at least 6 node started events")
            assertTrue(nodeCompletedCount >= 6, "Should have at least 6 node completed events")
        }

        testCtx.completeNow()
    }
}

/* ---------------- test helpers ---------------- */

class ParallelEventVerticle(
    private val eventAddress: String,
    private val sink: CopyOnWriteArrayList<ControllerEvent>,
) : BaseVerticle() {
    override fun resolveAddress(config: JsonObject) = eventAddress

    @MessageHandler fun onEvent(msg: Message<ControllerEvent>) = sink.add(msg.body())
}

fun initializeParallelTestWorkflow() =
    object : StartNodeVerticle<TestInput, TestEvent>() {
        override fun onStart(input: TestInput): List<TestEvent> = emptyList()
    }

fun trackingVerticle(
    stepName: String,
    counter: AtomicInteger,
    executionOrder: CopyOnWriteArrayList<String>,
) =
    lambda<TestAggregate, TestEvent> { context ->
        counter.incrementAndGet()
        executionOrder.add(stepName)
        listOf(testEvent {})
    }

fun parallelTrackingVerticle(
    stepName: String,
    flag: AtomicBoolean,
    executionOrder: CopyOnWriteArrayList<String>,
) =
    lambda<TestAggregate, TestEvent> { context ->
        flag.set(true)
        executionOrder.add(stepName)
        listOf(testEvent {})
    }

fun finalTrackingVerticle(
    stepName: String,
    flag: AtomicBoolean,
    executionOrder: CopyOnWriteArrayList<String>,
) =
    lambda<TestAggregate, TestEvent> { context ->
        flag.set(true)
        executionOrder.add(stepName)
        listOf(testEvent {})
    }
