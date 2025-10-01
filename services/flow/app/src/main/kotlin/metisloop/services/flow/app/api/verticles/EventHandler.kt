package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlin.math.min
import kotlinx.coroutines.delay
import metisloop.services.flow.app.FlowConst
import metisloop.services.flow.app.FlowContext
import metisloop.services.flow.db.enums.EventType
import metisloop.shared.lib.ext.toOffsetDateTime
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.controller.ControllerEvent

@Suppress("unused")
class EventHandler(private val flowContext: FlowContext) : BaseVerticle() {

    private val flowRunEventsDao = flowContext.daoFactory.createFlowRunEventsDao()
    private val flowRunsDao = flowContext.daoFactory.createFlowRunsDao()
    private val transactionManager = flowContext.daoFactory.createTransactionManager()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(FlowConst.VerticleAddress.FLOW_EVENTS_ADDRESS)
    }

    @MessageHandler
    suspend fun onControllerEvent(message: Message<ControllerEvent>) {
        val event = message.body()
        val runId = event.runId
        notify(event)
        persistWithRetry(runId, event.sequenceNumber, event)
    }

    private suspend fun persistWithRetry(
        runId: String,
        sequenceNumber: Int,
        event: ControllerEvent,
    ) {
        var attempt = 1
        while (true) {
            try {
                // Extract individual event and type
                val (eventData, eventType) =
                    when {
                        event.hasLifecycleEvent() ->
                            event.lifecycleEvent.toByteArray() to EventType.lifecycle
                        event.hasFlowEvent() -> event.flowEvent.toByteArray() to EventType.flow
                        else -> {
                            logWarn("Event has no lifecycle or flow event, skipping persistence")
                            return
                        }
                    }

                transactionManager.withDaos(flowRunsDao, flowRunEventsDao) {
                    flowRunEventsDao.insert(runId, sequenceNumber, eventData, eventType)
                    val timestamp = event.timestamp.toOffsetDateTime()
                    flowRunsDao.updateByFlowRunId(runId, timestamp)
                    if (event.hasLifecycleEvent()) {
                        val lifecycleEvent = event.lifecycleEvent
                        when {
                            lifecycleEvent.hasFlowStarted() -> {
                                flowRunsDao.markRunning(runId, timestamp)
                            }
                            lifecycleEvent.hasFlowCompleted() -> {
                                flowRunsDao.markCompleted(runId, timestamp)
                            }
                            lifecycleEvent.hasFlowFailed() -> {
                                flowRunsDao.markFailed(runId, timestamp)
                            }
                        }
                    }
                }
                logInfo(
                    "Persisted ${eventType?.name ?: "unknown"} event for run $runId with sequence $sequenceNumber (attempt $attempt)"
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

    private fun notify(event: ControllerEvent) {
        if (!event.hasLifecycleEvent()) {
            return
        }
        val lifecycleEvent = event.lifecycleEvent
        when {
            lifecycleEvent.hasFlowStarted() -> {
                notifySlack("Flow ${event.flowName} has Started", ":rocket:")
            }
            lifecycleEvent.hasFlowCompleted() -> {
                notifySlack("Flow ${event.flowName} has Completed", ":white_check_mark:")
            }
            lifecycleEvent.hasFlowFailed() -> {
                notifySlack("Flow ${event.flowName} has Failed", ":interrobang:")
            }
        }
    }
}
