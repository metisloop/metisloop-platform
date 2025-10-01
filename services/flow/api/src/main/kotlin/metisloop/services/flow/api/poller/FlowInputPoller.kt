package metisloop.services.flow.api.poller

import kotlinx.coroutines.delay
import metisloop.services.flow.api.client.FlowService

class FlowInputPoller(
    private val flowService: FlowService,
    private val maxAttempts: Int = 5,
    private val delayMillis: Long = 300L,
) {

    suspend fun pollForInputReadiness(flowRunId: String): InputReadyResult {
        var attempts = 0
        var lastEventResponse: metisloop.services.flow.api.GetLastFlowRunEventResponse? = null

        while (attempts < maxAttempts) {
            lastEventResponse = flowService.getLastFlowRunEvent(flowRunId)
            if (lastEventResponse.hasEvent() && lastEventResponse.event.hasLifecycleEvent()) {
                val lifecycleEvent = lastEventResponse.event.lifecycleEvent
                if (lifecycleEvent.hasNodeInputRequested()) {
                    return InputReadyResult.Ready(lifecycleEvent.nodeInputRequested.inputId)
                }
            }
            attempts++
            if (attempts < maxAttempts) {
                delay(delayMillis)
            }
        }

        return InputReadyResult.NotReady(
            "Flow is not ready to accept input after $maxAttempts attempts"
        )
    }

    sealed class InputReadyResult {
        data class Ready(val inputId: String) : InputReadyResult()

        data class NotReady(val reason: String) : InputReadyResult()
    }
}
