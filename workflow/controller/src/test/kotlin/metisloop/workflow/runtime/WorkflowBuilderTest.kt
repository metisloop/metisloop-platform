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

class WorkflowBuilderTest : VerticleTestCase() {

    private val workflowId = "test-workflow"
    private val runId = "test-run-id"
    private val executionId = "1234"
    private val stepCounter = AtomicInteger(0)
    private val doneReceived = AtomicBoolean(false)
    private val errorReceived = AtomicBoolean(false)
    private val eventAddress = "event.address"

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
                .start("init") { initializeTestWorkflow() }
                .step("start") { countingVerticle(stepCounter) }
                .loop({ stepCounter.get() >= 12 }) { loop ->
                    loop
                        .step("sub-flow-1-1") { countingVerticle(stepCounter) }
                        .step("sub-flow-1-2") { countingVerticle(stepCounter) }
                        .step("sub-flow-1-3") { countingVerticle(stepCounter) }
                        .step("another-step") { countingVerticle(stepCounter) }
                }
                .step("sub-flow-2-1") { countingVerticle(stepCounter) }
                .step("sub-flow-2-2") { countingVerticle(stepCounter) }
                .step("sub-flow-2-3") { countingVerticle(stepCounter) }
                .step("verify-completion") { verifyVerticle(doneReceived) }
                .step("throw-error") { throwError() }
                .onError("error-node") { verifyError(errorReceived) }
                .finish("workflow-completed") { countingVerticle(stepCounter) }
                .build()

        return workflow.toController(ctrContext)
    }

    @Test
    fun testVerticleLoopBehavior(vertx: Vertx, testCtx: VertxTestContext) {

        val captured = CopyOnWriteArrayList<ControllerEvent>()

        vertx.deployVerticle(EventVerticle(eventAddress, captured)).get()
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                startControllerRequest { this.input = testInput {}.pack() },
            )

        assertWithRetry(5.seconds) {
            /* basic side effects */
            assertTrue(doneReceived.get())
            assertEquals(16, stepCounter.get())

            /* error node */
            assertTrue(errorReceived.get())

            /* event stream */
            assertEquals(60, captured.size)
            assertTrue(
                captured.first().lifecycleEvent.hasFlowStarted(),
                "First event must be FlowStarted",
            )
            assertTrue(
                captured.last().lifecycleEvent.hasFlowCompleted(),
                "Last event must be FlowCompleted",
            )

            /* strictly increasing step-numbers 1‥14 */
            val steps =
                captured
                    .filter {
                        it.lifecycleEvent.hasNodeCompleted() || it.lifecycleEvent.hasNodeFailed()
                    }
                    .map {
                        if (it.lifecycleEvent.hasNodeCompleted())
                            it.lifecycleEvent.nodeCompleted.stepNumber
                        else it.lifecycleEvent.nodeFailed.stepNumber
                    }
            assertEquals((1..20).toList(), steps)
            assertEquals(20, captured.count { it.lifecycleEvent.hasNodeStarted() })
            assertEquals(18, captured.count { it.hasFlowEvent() })
            assertEquals(19, captured.count { it.lifecycleEvent.hasNodeCompleted() })
            assertEquals(1, captured.count { it.lifecycleEvent.hasNodeFailed() })
            assertEquals(1, captured.count { it.lifecycleEvent.hasFlowCompleted() })
            assertEquals(0, captured.count { it.lifecycleEvent.hasFlowFailed() })
        }

        testCtx.completeNow()
    }
}

/* ---------------- test helpers ---------------- */

class EventVerticle(
    private val eventAddress: String,
    private val sink: CopyOnWriteArrayList<ControllerEvent>,
) : BaseVerticle() {
    override fun resolveAddress(config: JsonObject) = eventAddress

    @MessageHandler fun onEvent(msg: Message<ControllerEvent>) = sink.add(msg.body())
}

fun initializeTestWorkflow() =
    object : StartNodeVerticle<TestInput, TestEvent>() {
        override fun onStart(input: TestInput): List<TestEvent> = emptyList()
    }

fun countingVerticle(counter: AtomicInteger) =
    lambda<TestAggregate, TestEvent> { context ->
        counter.incrementAndGet()
        listOf(testEvent {})
    }

fun verifyVerticle(done: AtomicBoolean) =
    lambda<TestAggregate, TestEvent> { context ->
        done.set(true)
        listOf(testEvent {})
    }

fun throwError() =
    lambda<TestAggregate, TestEvent> { context -> throw IllegalStateException("broken") }

fun verifyError(error: AtomicBoolean) =
    lambda<TestAggregate, TestEvent> { context ->
        error.set(true)
        listOf(testEvent {})
    }
