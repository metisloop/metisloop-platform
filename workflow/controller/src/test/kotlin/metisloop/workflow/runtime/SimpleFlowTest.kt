package metisloop.workflow.runtime

import io.vertx.core.Vertx
import io.vertx.junit5.VertxTestContext
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.proto.ext.pack
import metisloop.shared.test.VerticleTestCase
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.ext.buildController
import metisloop.workflow.controller.startControllerRequest
import metisloop.workflow.domain.Domain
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

class SimpleFlowTest : VerticleTestCase() {

    private val workflowId = "race-fix-test"
    private val runId = "race-fix-run"
    private val executionId = "race-fix-123"
    private val eventAddress = "race.fix.event.address"

    // Simple counters to verify execution
    private val startCounter = AtomicInteger(0)
    private val nodeACounter = AtomicInteger(0)
    private val nodeBCounter = AtomicInteger(0)
    private val endCounter = AtomicInteger(0)

    val ctrContext =
        ControllerContext.create(
            workflowName = workflowId,
            runId = runId,
            workflowId = executionId,
            eventAddress = eventAddress,
            codec = createTestDomain(),
        )

    override fun createVerticle(context: VertxTestContext): BaseVerticle {
        // Create a simple workflow that would trigger race conditions
        // Start -> NodeA, NodeB (parallel) -> End
        val workflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("start") { startNode() }
                .step("nodeA") { nodeA() }
                .step("nodeB") { nodeB() }
                .finish("end") { endNode() }
                .build()

        return workflow.buildController(ctrContext)
    }

    @Test
    fun testRaceConditionFixed(vertx: Vertx, testCtx: VertxTestContext) {
        // This test verifies that the race condition fix works correctly
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                startControllerRequest { this.input = testInput {}.pack() },
            )

        assertWithRetry(5.seconds) {
            // Verify all nodes executed properly
            assertTrue(startCounter.get() == 1, "Start should execute")
            assertTrue(nodeACounter.get() == 1, "NodeA should execute")
            assertTrue(nodeBCounter.get() == 1, "NodeB should execute")
            assertTrue(endCounter.get() == 1, "End should execute")
        }

        testCtx.completeNow()
    }

    private fun startNode() =
        object : StartNodeVerticle<TestInput, TestEvent>() {
            override fun onStart(input: TestInput): List<TestEvent> {
                startCounter.incrementAndGet()
                return listOf(testEvent {})
            }
        }

    private fun nodeA() =
        lambda<TestAggregate, TestEvent> { _ ->
            nodeACounter.incrementAndGet()
            listOf(testEvent {})
        }

    private fun nodeB() =
        lambda<TestAggregate, TestEvent> { _ ->
            nodeBCounter.incrementAndGet()
            listOf(testEvent {})
        }

    private fun endNode() =
        lambda<TestAggregate, TestEvent> { _ ->
            endCounter.incrementAndGet()
            listOf(testEvent {})
        }

    private fun createTestDomain(): Domain<TestInput, TestAggregate, TestEvent> =
        createDomain() // Use the standard test domain
}
