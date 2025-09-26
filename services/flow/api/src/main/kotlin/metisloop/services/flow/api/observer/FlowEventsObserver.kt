package metisloop.services.flow.api.observer

import com.google.protobuf.Message
import com.google.protobuf.Parser
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay
import metisloop.services.flow.api.FlowRunEvent
import metisloop.shared.lib.ext.unpack
import metisloop.shared.lib.patterns.CancellableObserver
import metisloop.shared.lib.patterns.observe
import metisloop.workflow.domain.LifecycleEvent
import org.slf4j.LoggerFactory

class FlowEventsObserver<E : Message>(private val parser: Parser<E>) : AutoCloseable {

    private val logger = LoggerFactory.getLogger(this::class.java)
    private val workflowFinished = AtomicBoolean(false)
    private val flowEvents = CopyOnWriteArrayList<E>()
    private val lifecycleEvents = CopyOnWriteArrayList<LifecycleEvent>()
    private lateinit var observer: CancellableObserver<Any, FlowRunEvent>

    fun observe(onFlowEvent: (E) -> Unit = {}) =
        observe<FlowRunEvent>(
                onNext = { streamEvent ->
                    if (streamEvent.hasLifecycleEvent()) {
                        lifecycleEvents.add(streamEvent.lifecycleEvent)
                        val lifecycleEvent = streamEvent.lifecycleEvent
                        if (lifecycleEvent.hasFlowCompleted() || lifecycleEvent.hasFlowFailed()) {
                            workflowFinished.set(true)
                        }
                    }
                    if (streamEvent.hasFlowEvent()) {

                        val event = streamEvent.flowEvent.unpack(parser)

                        println("""
                            
                            $event
                            
                            
                        """.trimIndent())


                        flowEvents.add(event)
                        onFlowEvent(event)
                    }
                },
                onError = { workflowFinished.set(true) },
                onComplete = { workflowFinished.set(true) },
            )
            .also { observer = it }

    suspend fun awaitFinish(timeout: Duration = 1.minutes) = run {
        val start = System.currentTimeMillis()
        while (!workflowFinished.get()) {
            delay(10)
            if (System.currentTimeMillis() - start > timeout.inWholeMilliseconds) {
                throw RuntimeException("Flow did not finish within $timeout.inWholeMilliseconds ms")
            }
        }
    }

    suspend fun awaitEvent(timeout: Duration = 10.minutes, predicate: (E) -> Boolean): E? = run {
        val start = System.currentTimeMillis()
        var foundEvent: E?
        while (true) {
            foundEvent = flowEvents.firstOrNull(predicate)
            if (foundEvent != null) {
                logger.info("Matched event: $foundEvent")
                break
            }
            delay(10)
            if (System.currentTimeMillis() - start > timeout.inWholeMilliseconds) {
                logger.warn("Event not found after ${timeout.inWholeMilliseconds} milliseconds")
                break
            }
        }
        foundEvent
    }

    override fun close() {
        logger.info("Closing Flow Event Observer")
        observer.cancel("stream cancelled")
    }

    fun isFinished() = workflowFinished.get()

    fun flowEvents() = flowEvents.toList()

    fun lifecycleEvents() = lifecycleEvents.toList()
}
