package metisloop.workflow.runtime

import io.vertx.core.Vertx
import io.vertx.junit5.VertxTestContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import metisloop.shared.lib.ext.pack
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.test.VerticleTestCase
import metisloop.workflow.controller.ControllerContext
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

class RoutingBehaviorTest : VerticleTestCase() {

    private val routingCounter = AtomicInteger(0)
    private val newUserReceived = AtomicBoolean(false)
    private val returningUserReceived = AtomicBoolean(false)
    private val routingDoneReceived = AtomicBoolean(false)

    override fun createVerticle(context: VertxTestContext): BaseVerticle {
        val routingWorkflow =
            buildWorkflow<TestInput, TestAggregate, TestEvent>()
                .start("init") { initializeTestWorkflow() }
                .step("start") {
                    lambda<TestAggregate, TestEvent> { context ->
                        routingCounter.incrementAndGet()
                        listOf(testEvent {})
                    }
                }
                .route({ routingCounter.get() == 1 }) { route ->
                    route.step("onboarding") {
                        lambda<TestAggregate, TestEvent> { context ->
                            newUserReceived.set(true)
                            listOf(testEvent {})
                        }
                    }
                }
                .route({ routingCounter.get() == 3 }) { route ->
                    route.step("resume") {
                        lambda<TestAggregate, TestEvent> { context ->
                            returningUserReceived.set(true)
                            listOf(testEvent {})
                        }
                    }
                }
                .step("after-routing") {
                    lambda<TestAggregate, TestEvent> { context ->
                        routingDoneReceived.set(true)
                        listOf(testEvent {})
                    }
                }
                .finish("routing-completed") {
                    lambda<TestAggregate, TestEvent> { context -> listOf(testEvent {}) }
                }
                .build()

        val ctrCtx =
            ControllerContext.create(
                workflowName = "routing-test",
                runId = "run-123",
                workflowId = "routing-123",
                eventAddress = "routing.events",
                codec = createDomain(),
                serviceProvider = SimpleServiceProvider(),
            )

        return routingWorkflow.toController(ctrCtx)
    }

    @Test
    fun testRoutingBehavior(vertx: Vertx, testCtx: VertxTestContext) {
        val routingContext =
            ControllerContext.create(
                workflowName = "routing-test",
                runId = "run-123",
                workflowId = "routing-123",
                eventAddress = "routing.events",
                codec = createDomain(),
                serviceProvider = SimpleServiceProvider(),
            )

        vertx
            .eventBus()
            .send(
                routingContext.controllerAddress,
                startControllerRequest { this.input = testInput {}.pack() },
            )

        assertWithRetry(3.seconds) {
            assertTrue(newUserReceived.get(), "New user route should have been executed")
            assertTrue(routingDoneReceived.get(), "After-routing step should have been executed")
            assertTrue(
                !returningUserReceived.get(),
                "Returning user route should not have been executed",
            )
            assertEquals(1, routingCounter.get(), "Start step should have been executed once")
        }

        testCtx.completeNow()
    }

    // Helper functions needed by the test
    private fun initializeTestWorkflow() =
        object : StartNodeVerticle<TestInput, TestEvent>() {
            override fun onStart(input: TestInput): List<TestEvent> = listOf(testEvent {})
        }

    private fun countingVerticle(counter: AtomicInteger) =
        lambda<TestAggregate, TestEvent> { context ->
            counter.incrementAndGet()
            listOf(testEvent {})
        }
}
