package metisloop.tests.integration.flows

import com.google.protobuf.Message
import com.google.protobuf.Parser
import java.util.concurrent.atomic.AtomicBoolean
import metisloop.services.flow.api.FlowRunEvent
import metisloop.shared.lib.patterns.observeSafely
import metisloop.shared.proto.ext.unpack
import metisloop.workflow.domain.LifecycleEvent

class TestFlowObserver<E : Message>(private val parser: Parser<E>) {

    private val workflowFinished = AtomicBoolean(false)
    private val flowEvents = mutableListOf<E>()
    private val lifecycleEvents = mutableListOf<LifecycleEvent>()

    fun observe() =
        observeSafely<FlowRunEvent>(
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
                    flowEvents.add(event)
                }
            },
            onError = { workflowFinished.set(true) },
            onComplete = { workflowFinished.set(true) },
        )

    fun awaitFinish(maxWaitMillis: Long = 60000) = run {
        val start = System.currentTimeMillis()
        while (!workflowFinished.get()) {
            Thread.sleep(50)
            if (System.currentTimeMillis() - start > maxWaitMillis) {
                throw RuntimeException("Flow did not finish within $maxWaitMillis ms")
            }
        }
    }

    fun isFinished() = workflowFinished.get()

    fun flowEvents() = flowEvents.toList()

    fun lifecycleEvents() = flowEvents.toList()
}
