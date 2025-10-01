package metisloop.services.flow.app.api

import metisloop.services.flow.db.enums.EventType
import metisloop.services.flow.db.tables.records.FlowRunEventsRecord
import metisloop.services.flow.db.tables.records.FlowRunsRecord
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.proto.ProtoBytes
import metisloop.workflow.controller.ControllerEvent
import metisloop.workflow.controller.controllerEvent
import metisloop.workflow.domain.LifecycleEvent

fun asControllerEvent(eventRecord: FlowRunEventsRecord, flowRun: FlowRunsRecord) =
    asControllerEvent(eventRecord, flowRun.flowName!!, flowRun.flowId!!, flowRun.flowRunId!!)

fun asControllerEvent(
    eventRecord: FlowRunEventsRecord,
    flowName: String,
    flowId: String,
    runId: String,
): ControllerEvent = controllerEvent {
    this.flowName = flowName
    this.flowId = flowId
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
            throw IllegalStateException("Event type is null for event id ${eventRecord.id}")
        }
    }
}
