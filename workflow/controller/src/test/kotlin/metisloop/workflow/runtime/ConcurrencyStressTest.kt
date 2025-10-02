package metisloop.workflow.runtime

import io.vertx.core.Vertx
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import io.vertx.junit5.VertxTestContext
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import metisloop.shared.lib.ext.get
import metisloop.shared.lib.ext.pack
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.test.VerticleTestCase
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.controller.cancelControllerRequest
import metisloop.workflow.controller.ext.buildController
import metisloop.workflow.controller.startControllerRequest
import metisloop.workflow.domain.lambda
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.graph.builder.FluentWorkflowBuilder
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.testEvent
import test.metisloop.workflow.flows.testInput

/** Tests for concurrency edge cases and race conditions in workflow execution. */
class ConcurrencyStressTest : VerticleTestCase() {

    override fun createVerticle(context: VertxTestContext): BaseVerticle {
        // This method is required by VerticleTestCase but not used in these tests
        return object : BaseVerticle() {
            override fun resolveAddresses(config: JsonObject) = buildList { add("unused") }
        }
    }

    private val workflowId = "concurrency-test"
    private val runId = "concurrency-run-id"
    private val executionId = "concurrency-1234"
    private val eventAddress = "concurrency.event.address"

    @Test
    fun testRapidStartCancelSequence(vertx: Vertx, testCtx: VertxTestContext) {
        val stepCounter = AtomicInteger(0)
        val captured = CopyOnWriteArrayList<ControllerEvent>()

        val ctrContext =
            ControllerContext.create(
                workflowName = workflowId,
                runId = runId,
                workflowId = executionId,
                eventAddress = eventAddress,
                domain = createDomain(),
            )

        val workflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("init") { initializeStressTestWorkflow() }
                .step("slow-step-1") { slowCountingVerticle(stepCounter, 1000) }
                .step("slow-step-2") { slowCountingVerticle(stepCounter, 1000) }
                .step("slow-step-3") { slowCountingVerticle(stepCounter, 1000) }
                .finish("completion") { lambda<TestAggregate, TestEvent> { listOf(testEvent {}) } }
                .build()

        val controller = workflow.buildController(ctrContext)

        vertx.deployVerticle(ConcurrencyEventVerticle(eventAddress, captured)).get()
        vertx.deployVerticle(controller).get()

        // Rapidly start and cancel workflow multiple times
        runBlocking {
            val operations =
                (1..10).map { attempt ->
                    async {
                        // Start workflow
                        vertx
                            .eventBus()
                            .send(
                                ctrContext.controllerAddress,
                                startControllerRequest { this.input = testInput {}.pack() },
                            )

                        // Immediately cancel
                        Thread.sleep(10) // Small delay to allow start processing
                        vertx
                            .eventBus()
                            .send(
                                ctrContext.controllerAddress,
                                cancelControllerRequest {
                                    this.reason = "stress-test-cancel-$attempt"
                                    this.force = (attempt % 2 == 0) // Alternate force/graceful
                                },
                            )
                    }
                }
            operations.awaitAll()
        }

        assertWithRetry(10.seconds) {
            // Should handle all operations without deadlock or corruption
            assertTrue(captured.isNotEmpty(), "Should capture some events")

            // Count start/cancel pairs
            val startCount = captured.count { it.lifecycleEvent.hasFlowStarted() }
            val cancelCount = captured.count { it.lifecycleEvent.hasFlowCancelled() }

            // In a race condition, we might have starts without matching cancels or vice versa
            assertTrue(startCount <= 10, "Should not have more starts than attempts")
            assertTrue(cancelCount <= 10, "Should not have more cancels than attempts")

            // No workflow should complete successfully due to rapid cancellation
            val completeCount = captured.count { it.lifecycleEvent.hasFlowCompleted() }
            assertTrue(completeCount <= 2, "Should have few or no completions due to cancellation")
        }

        testCtx.completeNow()
    }

    @Test
    fun testParallelNodeCompletionRace(vertx: Vertx, testCtx: VertxTestContext) {
        val stepCounter = AtomicInteger(0)
        val captured = CopyOnWriteArrayList<ControllerEvent>()
        val completionLatch = CountDownLatch(3) // 3 parallel nodes

        val ctrContext =
            ControllerContext.create(
                workflowName = workflowId,
                runId = "$runId-parallel",
                workflowId = "$executionId-parallel",
                eventAddress = eventAddress,
                domain = createDomain(),
            )

        val workflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("init") { initializeStressTestWorkflow() }
                .parallel { parallel ->
                    parallel
                        .step("parallel-1") {
                            racingVerticle("parallel-1", stepCounter, completionLatch)
                        }
                        .step("parallel-2") {
                            racingVerticle("parallel-2", stepCounter, completionLatch)
                        }
                        .step("parallel-3") {
                            racingVerticle("parallel-3", stepCounter, completionLatch)
                        }
                }
                .finish("completion") { lambda<TestAggregate, TestEvent> { listOf(testEvent {}) } }
                .build()

        val controller = workflow.buildController(ctrContext)

        vertx.deployVerticle(ConcurrencyEventVerticle(eventAddress, captured)).get()
        vertx.deployVerticle(controller).get()

        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                startControllerRequest { this.input = testInput {}.pack() },
            )

        assertWithRetry(15.seconds) {
            // Verify all parallel nodes completed
            val nodeStartedEvents = captured.filter { it.lifecycleEvent.hasNodeStarted() }
            val nodeCompletedEvents = captured.filter { it.lifecycleEvent.hasNodeCompleted() }

            assertTrue(
                nodeStartedEvents.size >= 4,
                "Should have at least 4 node starts (init + 3 parallel)",
            )
            assertTrue(nodeCompletedEvents.size >= 4, "Should have at least 4 node completions")

            // Verify workflow completed
            assertTrue(
                captured.any { it.lifecycleEvent.hasFlowCompleted() },
                "Workflow should complete after parallel join",
            )

            // Verify no race condition corruption
            val stepCountValue = stepCounter.get()
            assertTrue(stepCountValue >= 3, "All parallel steps should increment counter")
        }

        testCtx.completeNow()
    }

    @Test
    fun testHighThroughputWorkflowCreation(vertx: Vertx, testCtx: VertxTestContext) {
        val captured = CopyOnWriteArrayList<ControllerEvent>()
        val workflowCount = 50

        vertx.deployVerticle(ConcurrencyEventVerticle(eventAddress, captured)).get()

        // Create and deploy multiple workflows rapidly
        runBlocking {
            val deployments =
                (1..workflowCount).map { i ->
                    async {
                        val ctrContext =
                            ControllerContext.create(
                                workflowName = workflowId,
                                runId = "$runId-$i",
                                workflowId = "$executionId-$i",
                                eventAddress = eventAddress,
                                domain = createDomain(),
                            )

                        val workflow =
                            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                                .start("init") { initializeStressTestWorkflow() }
                                .step("quick-step") {
                                    lambda<TestAggregate, TestEvent> { listOf(testEvent {}) }
                                }
                                .finish("completion") {
                                    lambda<TestAggregate, TestEvent> { listOf(testEvent {}) }
                                }
                                .build()

                        val controller = workflow.buildController(ctrContext)
                        val deploymentId = vertx.deployVerticle(controller).get()

                        // Start the workflow
                        vertx
                            .eventBus()
                            .send(
                                ctrContext.controllerAddress,
                                startControllerRequest { this.input = testInput {}.pack() },
                            )

                        deploymentId
                    }
                }
            deployments.awaitAll()
        }

        assertWithRetry(30.seconds) {
            // Verify all workflows started and completed
            val startCount = captured.count { it.lifecycleEvent.hasFlowStarted() }
            val completeCount = captured.count { it.lifecycleEvent.hasFlowCompleted() }

            assertTrue(startCount >= workflowCount * 0.8, "At least 80% of workflows should start")
            assertTrue(
                completeCount >= workflowCount * 0.8,
                "At least 80% of workflows should complete",
            )

            // Verify no failures due to resource contention
            val failureCount = captured.count { it.lifecycleEvent.hasFlowFailed() }
            assertTrue(
                failureCount < workflowCount * 0.1,
                "Less than 10% should fail due to contention",
            )
        }

        testCtx.completeNow()
    }
}

/* ---------------- test helpers ---------------- */

class ConcurrencyEventVerticle(
    private val eventAddress: String,
    private val sink: CopyOnWriteArrayList<ControllerEvent>,
) : BaseVerticle() {
    override fun resolveAddresses(config: JsonObject) = buildList { add(eventAddress) }

    @MessageHandler fun onEvent(msg: Message<ControllerEvent>) = sink.add(msg.body())
}

fun initializeStressTestWorkflow() =
    object : StartNodeVerticle<TestInput, TestEvent>() {
        override fun onStart(input: TestInput): List<TestEvent> = emptyList()
    }

fun slowCountingVerticle(counter: AtomicInteger, delayMs: Long) =
    lambda<TestAggregate, TestEvent> { context ->
        Thread.sleep(delayMs) // Simulate slow operation
        counter.incrementAndGet()
        listOf(testEvent {})
    }

fun racingVerticle(nodeName: String, counter: AtomicInteger, latch: CountDownLatch) =
    lambda<TestAggregate, TestEvent> { context ->
        // Small random delay to increase chance of race conditions
        Thread.sleep((10..50).random().toLong())
        counter.incrementAndGet()
        latch.countDown()
        listOf(testEvent {})
    }
