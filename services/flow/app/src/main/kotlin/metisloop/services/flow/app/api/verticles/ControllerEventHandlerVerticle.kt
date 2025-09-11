package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlin.math.min
import kotlinx.coroutines.delay
import metisloop.services.flow.FlowConst
import metisloop.services.flow.app.FlowContext
import metisloop.shared.lib.ext.toOffsetDateTime
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.controller.ControllerEvent

@Suppress("unused")
class ControllerEventHandlerVerticle(private val flowContext: FlowContext) : BaseVerticle() {

    private val flowRunEventsDao = flowContext.daoFactory.createFlowRunEventsDao()
    private val flowRunsDao = flowContext.daoFactory.createFlowRunsDao()
    private val transactionManager = flowContext.daoFactory.createTransactionManager()

    override fun resolveAddress(config: JsonObject): String {
        return FlowConst.VerticleAddress.FLOW_EVENTS_ADDRESS
    }

    @MessageHandler
    suspend fun onControllerEvent(message: Message<ControllerEvent>) {
        val event = message.body()
        val runId = event.runId
        val eventBytes = event.toByteArray()

        persistWithRetry(runId, event.sequenceNumber, event)

        if (event.hasLifecycleEvent()) {
            val lifecyckleEvent = event.lifecycleEvent
        }
    }

    private suspend fun persistWithRetry(
        runId: String,
        sequenceNumber: Int,
        event: ControllerEvent,
    ) {
        var attempt = 1
        while (true) {
            try {
                transactionManager.withDaos(flowRunsDao, flowRunEventsDao) {
                    flowRunEventsDao.insert(runId, sequenceNumber, event.toByteArray())
                    val timestamp = event.timestamp.toOffsetDateTime()
                    flowRunsDao.updateByFlowRunId(runId, timestamp)
                    if (event.hasLifecycleEvent()) {
                        val lifecycleEvent = event.lifecycleEvent

                        when {
                            lifecycleEvent.hasFlowStarted() -> {
                                // flowRun is running status
                            }
                            lifecycleEvent.hasFlowCompleted() -> {
                                flowRunsDao.markCompleted(runId, timestamp)
                                // flow run status is completed
                            }
                            lifecycleEvent.hasFlowFailed() -> {
                                flowRunsDao.markCompleted(runId, timestamp)
                                // flow run status is failed
                            }
                        }
                    }
                }
                logInfo(
                    "Persisted controller event for run $runId with sequence $sequenceNumber (attempt $attempt)"
                )
                return
            } catch (e: Exception) {
                val delayMillis =
                    min(5000L, 100L * (1L shl (attempt - 1))) // exponential backoff capped at 5s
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
