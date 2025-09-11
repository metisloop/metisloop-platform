package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlinx.coroutines.delay
import metisloop.services.flow.FlowConst
import metisloop.services.flow.app.FlowContext
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.controller.ControllerEvent
import kotlin.math.min

@Suppress("unused")
class FlowRunPersisterVerticle(private val flowContext: FlowContext) : BaseVerticle() {

    private val flowRunEventsDao = flowContext.daoFactory.createFlowRunEventsDao()

    override fun resolveAddress(config: JsonObject): String {
        return FlowConst.VerticleAddress.FLOW_EVENTS_ADDRESS
    }

    @MessageHandler
    suspend fun onControllerEvent(message: Message<ControllerEvent>) {
        val event = message.body()
        val runId = event.runId
        val eventBytes = event.toByteArray()

        persistWithRetry(runId, event.sequenceNumber, eventBytes)
    }

    private suspend fun persistWithRetry(
        runId: String,
        sequenceNumber: Int,
        eventBytes: ByteArray
    ) {
        var attempt = 1
        while (true) {
            try {
                flowRunEventsDao.insert(runId, sequenceNumber, eventBytes)
                logInfo(
                    "Persisted controller event for run $runId with sequence $sequenceNumber (attempt $attempt)"
                )
                return
            } catch (e: Exception) {
                val delayMillis = min(5000L, 100L * (1L shl (attempt - 1))) // exponential backoff capped at 5s
                logWarn(
                    "Failed to persist controller event for run $runId (seq=$sequenceNumber), " +
                            "attempt=$attempt, retrying in ${delayMillis}ms: ${e.message}"
                )
                delay(delayMillis) // suspend instead of blocking
                attempt++
            }
        }
    }
}
