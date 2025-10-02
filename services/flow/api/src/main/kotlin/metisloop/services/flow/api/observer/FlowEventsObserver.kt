package metisloop.services.flow.api.observer

import com.google.protobuf.Message
import com.google.protobuf.Parser
import java.lang.Thread.sleep
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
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
    private val allFlowEvents = CopyOnWriteArrayList<E>()
    private val polledFlowEvents = CopyOnWriteArrayList<E>()
    private val polledLifecycleEvents = CopyOnWriteArrayList<LifecycleEvent>()
    private lateinit var observer: CancellableObserver<Any, FlowRunEvent>

    fun observe(onFlowEvent: (E) -> Unit = {}) =
        observe<FlowRunEvent>(
                onNext = { streamEvent ->
                    if (streamEvent.hasLifecycleEvent()) {
                        polledLifecycleEvents.add(streamEvent.lifecycleEvent)
                        val lifecycleEvent = streamEvent.lifecycleEvent
                        if (lifecycleEvent.hasFlowCompleted() || lifecycleEvent.hasFlowFailed()) {
                            workflowFinished.set(true)
                        }
                    }
                    if (streamEvent.hasFlowEvent()) {
                        val event = streamEvent.flowEvent.unpack(parser)
                        polledFlowEvents.add(event)
                        allFlowEvents.add(event)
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

    fun awaitEvent(timeout: Duration = 10.minutes, predicate: (E) -> Boolean): E? = run {
        val start = System.currentTimeMillis()
        var foundEvent: E?
        while (true) {
            foundEvent = polledFlowEvents.firstOrNull(predicate)
            if (foundEvent != null) {
                logger.info("Matched event: $foundEvent")
                break
            }
            sleep(10)
            if (System.currentTimeMillis() - start > timeout.inWholeMilliseconds) {
                logger.warn("Event not found after ${timeout.inWholeMilliseconds} milliseconds")
                break
            }
        }
        foundEvent
    }

    fun pollFlowUntil(timeout: Duration = 10.seconds, predicate: (E) -> Boolean): E = run {
        val start = System.currentTimeMillis()
        var matched: E? = null
        while (true) {
            val nextEvent = polledFlowEvents.firstOrNull()
            if (nextEvent != null) {
                polledFlowEvents.remove(nextEvent) // discard
                if (predicate(nextEvent)) {
                    matched = nextEvent
                    logger.info("Matched event via pollUntil: $matched")
                    break
                } else {
                    logger.debug("Discarded event: $nextEvent")
                }
            } else {
                sleep(10) // wait for new events
            }

            if (System.currentTimeMillis() - start > timeout.inWholeMilliseconds) {
                logger.warn("pollUntil timeout after ${timeout.inWholeMilliseconds} ms")
                break
            }
        }
        matched ?: throw IllegalStateException("No matching flow event found within $timeout")
    }

    fun pollLifecycleUntil(
        timeout: Duration = 10.seconds,
        predicate: (LifecycleEvent) -> Boolean,
    ): LifecycleEvent = run {
        val start = System.currentTimeMillis()
        var matched: LifecycleEvent? = null
        while (true) {
            val nextEvent = polledLifecycleEvents.firstOrNull()
            if (nextEvent != null) {
                polledLifecycleEvents.remove(nextEvent) // discard
                if (predicate(nextEvent)) {
                    matched = nextEvent
                    logger.info("Matched lifecycle event via pollLifecycleUntil: $matched")
                    break
                } else {
                    logger.debug("Discarded lifecycle event: $nextEvent")
                }
            } else {
                sleep(10) // wait for new lifecycle events
            }

            if (System.currentTimeMillis() - start > timeout.inWholeMilliseconds) {
                logger.warn("pollLifecycleUntil timeout after ${timeout.inWholeMilliseconds} ms")
                break
            }
        }
        matched ?: throw IllegalStateException("No matching lifecycle event found within $timeout")
    }

    override fun close() {
        logger.info("Closing Flow Event Observer")
        observer.cancel("stream cancelled")
    }

    fun isFinished() = workflowFinished.get()

    fun flowEvents() = allFlowEvents.toList()

    fun lifecycleEvents() = polledLifecycleEvents.toList()
}
