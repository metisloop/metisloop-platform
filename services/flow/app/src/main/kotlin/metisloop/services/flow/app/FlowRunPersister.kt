package metisloop.services.flow.app

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.FlowConst
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.controller.ControllerEvent

@Suppress("unused")
class FlowRunPersister(private val flowContext: FlowContext) : BaseVerticle() {

    private val flowRunEventsDao = flowContext.daoFactory.createFlowRunEventsDao()

    override fun resolveAddress(config: JsonObject): String {
        return FlowConst.VerticleAddress.WORKFLOW_EVENTS_ADDRESS
    }

    @MessageHandler
    fun onControllerEvent(message: Message<ControllerEvent>) {
        val event = message.body()
        val runId = event.runId

        try {
            val eventBytes = event.toByteArray()
            flowRunEventsDao.insert(runId, event.sequenceNumber, eventBytes)
            logInfo(
                "Persisted controller event for run $runId with sequence ${event.sequenceNumber}"
            )
        } catch (e: Exception) {
            logError("Failed to persist controller event for run $runId: ${e.message}", e)
        }
    }
}
