package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.FlowRunEventKt
import metisloop.services.flow.api.GetLastFlowRunEventRequest
import metisloop.services.flow.api.flowRunEvent
import metisloop.services.flow.api.getLastFlowRunEventResponse
import metisloop.services.flow.app.FlowConst.VerticleAddress
import metisloop.services.flow.app.FlowContext
import metisloop.services.flow.db.enums.EventType
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.ext.notFoundStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ProtoBytes
import metisloop.workflow.controller.controllerEvent
import metisloop.workflow.domain.LifecycleEvent

@Suppress("unused")
class GetLastFlowRunEvent(context: FlowContext) : BaseVerticle() {

    private val flowRunEventsDao = context.daoFactory.createFlowRunEventsDao()
    private val flowRunsDao = context.daoFactory.createFlowRunsDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(VerticleAddress.GET_LAST_FLOW_RUN_EVENT_ADDRESS)
    }

    @MessageHandler
    suspend fun onGetLastFlowRunEvent(message: Message<GetLastFlowRunEventRequest>) {
        val request = message.body()
        val runId = request.runId
        logInfo("Received request to get last flow run event for run: $runId")

        val eventRecord = flowRunEventsDao.findLastEventByRunId(runId)

        if (eventRecord == null || eventRecord.eventData == null) {
            logInfo("No event found for run: $runId")
            message.reply(getLastFlowRunEventResponse { this.status = notFoundStatus() })
            return
        }

        // Load flow_runs record once to get metadata
        val flowRun = flowRunsDao.findByFlowRunId(runId)
        if (flowRun == null) {
            logInfo("Flow run not found for run: $runId")
            message.reply(getLastFlowRunEventResponse { this.status = notFoundStatus() })
            return
        }

        // Reconstruct ControllerEvent from individual event data
        val controllerEvent = controllerEvent {
            this.flowName = flowRun.flowName ?: ""
            this.flowId = flowRun.flowId ?: ""
            this.runId = runId
            this.sequenceNumber = eventRecord.sequenceNumber!!
            this.timestamp = eventRecord.createdAt!!.asProtoTimestamp()

            when (eventRecord.eventType) {
                EventType.lifecycle -> {
                    this.lifecycleEvent = LifecycleEvent.parseFrom(eventRecord.eventData)
                }
                EventType.flow -> {
                    this.flowEvent = ProtoBytes.parseFrom(eventRecord.eventData)
                }
                null -> {
                    // Should not happen with non-nullable constraint
                }
            }
        }

        val flowRunEvent = flowRunEvent {
            this.metadata =
                FlowRunEventKt.metadata {
                    this.flowName = controllerEvent.flowName
                    this.flowId = controllerEvent.flowId
                    this.runId = controllerEvent.runId
                    this.createdAt = controllerEvent.timestamp
                }
            if (controllerEvent.hasLifecycleEvent())
                this.lifecycleEvent = controllerEvent.lifecycleEvent
            if (controllerEvent.hasFlowEvent()) this.flowEvent = controllerEvent.flowEvent
        }

        logInfo("Found last event for run $runId with sequence ${eventRecord.sequenceNumber}")
        message.reply(
            getLastFlowRunEventResponse {
                this.status = successStatus()
                this.event = flowRunEvent
            }
        )
    }
}
