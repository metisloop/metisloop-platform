package metisloop.workflow.runtime

import io.vertx.core.Vertx
import io.vertx.junit5.VertxTestContext
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import metisloop.shared.lib.ext.pack
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.test.VerticleTestCase
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.ext.buildController
import metisloop.workflow.controller.startControllerRequest
import metisloop.workflow.domain.lambda
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.graph.builder.FluentWorkflowBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.testEvent
import test.metisloop.workflow.flows.testInput

/**
 * Simplified test to isolate route-in-loop bug.
 * Single loop with a route at the end.
 */
class SimpleLoopRouteTest : VerticleTestCase() {

    private val workflowId = "simple-loop-route-test"
    private val runId = "simple-loop-route-run"
    private val executionId = "simple-loop-route-123"
    private val eventAddress = "simple.loop.route.event.address"

    private val loopCounter = AtomicInteger(0)
    private val routeCounter = AtomicInteger(0)

    val ctrContext =
        ControllerContext.create(
            workflowName = workflowId,
            runId = runId,
            workflowId = executionId,
            eventAddress = eventAddress,
            domain = createDomain(),
        )

    override fun createVerticle(context: VertxTestContext): BaseVerticle {
        val workflow =
            FluentWorkflowBuilder<TestInput, TestAggregate, TestEvent>()
                .start("init") { initializeTestWorkflow() }
                .whileTrue({ loopCounter.get() < 3 }) { loop ->
                    loop
                        .step("loop-step") {
                            lambda<TestAggregate, TestEvent> { _ ->
                                loopCounter.incrementAndGet()
                                listOf(testEvent {})
                            }
                        }
                        .route({ loopCounter.get() >= 1 }) { route ->
                            route.step("route-step") {
                                lambda<TestAggregate, TestEvent> { _ ->
                                    routeCounter.incrementAndGet()
                                    listOf(testEvent {})
                                }
                            }
                        }
                }
                .finish("done") {
                    lambda<TestAggregate, TestEvent> { _ -> listOf(testEvent {}) }
                }
                .build()

        return workflow.buildController(ctrContext)
    }

    @Test
    fun testRouteInLoopFiresOnEachIteration(vertx: Vertx, testCtx: VertxTestContext) {
        vertx
            .eventBus()
            .send(
                ctrContext.controllerAddress,
                startControllerRequest { this.input = testInput {}.pack() },
            )

        assertWithRetry(10.seconds) {
            assertEquals(3, loopCounter.get(), "Loop should run 3 times")
            assertEquals(
                3,
                routeCounter.get(),
                "Route should fire 3 times (once per loop iteration when condition is true)",
            )
        }

        testCtx.completeNow()
    }

    private fun initializeTestWorkflow() =
        object : StartNodeVerticle<TestInput, TestEvent>() {
            override fun onStart(input: TestInput): List<TestEvent> = listOf(testEvent {})
        }
}
