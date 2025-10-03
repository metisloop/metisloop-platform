package metisloop.services.flow.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.FlowRun
import metisloop.services.flow.api.ListFlowRunsRequest
import metisloop.services.flow.api.flowRun
import metisloop.services.flow.api.listFlowRunsResponse
import metisloop.services.flow.app.FlowConst.VerticleAddress
import metisloop.services.flow.app.FlowContext
import metisloop.services.flow.db.enums.FlowRunStatus as DbFlowRunStatus
import metisloop.services.flow.db.tables.records.FlowRunsRecord
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.ext.notFoundStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.ext.validationFailedStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ListFlowRuns(context: FlowContext) : BaseVerticle() {

    private val flowDao = context.daoFactory.createFlowDao()
    private val flowRunDao = context.daoFactory.createFlowRunsDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(VerticleAddress.LIST_FLOW_RUNS_ADDRESS)
    }

    @MessageHandler
    suspend fun onListFlowRuns(message: Message<ListFlowRunsRequest>) {
        val request = message.body()
        logInfo("Received request to list flow runs with filter: ${request.filter}")

        val flowRunRecords =
            when {
                request.filter.hasFlowRunId() -> {
                    logInfo("Filtering by flow_run_id: ${request.filter.flowRunId}")
                    val record = flowRunDao.findByFlowRunId(request.filter.flowRunId)
                    if (record != null) listOf(record) else emptyList()
                }
                request.filter.hasFlowIds() -> {
                    logInfo("Filtering by flow_id: ${request.filter.flowIds}")
                    // First check if the flow exists
                    val flowExists = flowDao.findByFlowIds(request.filter.flowIds.flowIdsList)
                    if (flowExists.isEmpty()) {
                        logInfo("Flows not found for IDs: ${request.filter.flowIds}")
                        message.reply(listFlowRunsResponse { this.status = notFoundStatus() })
                        return
                    }
                    flowRunDao.findByFlowIds(request.filter.flowIds.flowIdsList)
                }
                request.filter.hasRef() -> {
                    logInfo("Filtering by ref: ${request.filter.ref}")
                    flowRunDao.findByRef(request.filter.ref)
                }
                else -> {
                    logInfo("No filter provided in request")
                    message.reply(listFlowRunsResponse { this.status = validationFailedStatus() })
                    return
                }
            }

        logInfo("Found ${flowRunRecords.size} flow runs")
        message.reply(
            listFlowRunsResponse {
                this.status = successStatus()
                this.flowRun.addAll(flowRunRecords.map { it.toProtoFlowRun() })
            }
        )
    }

    private fun FlowRunsRecord.toProtoFlowRun(): FlowRun = flowRun {
        this.id = this@toProtoFlowRun.flowRunId ?: ""
        this.flowId = this@toProtoFlowRun.flowId ?: ""
        this.status = mapDatabaseStatusToProtoStatus(this@toProtoFlowRun.status)
        this@toProtoFlowRun.startedAt?.let { this.createdAt = it.asProtoTimestamp() }
        this@toProtoFlowRun.updatedAt?.let { this.updatedAt = it.asProtoTimestamp() }
        this@toProtoFlowRun.completedAt?.let { this.completedAt = it.asProtoTimestamp() }
        this@toProtoFlowRun.externalReference?.let { this.ref = it }
    }

    private fun mapDatabaseStatusToProtoStatus(dbStatus: DbFlowRunStatus?): FlowRun.FlowRunStatus {
        return when (dbStatus) {
            DbFlowRunStatus.queued -> FlowRun.FlowRunStatus.FLOW_RUN_STATUS_QUEUED
            DbFlowRunStatus.running -> FlowRun.FlowRunStatus.FLOW_RUN_STATUS_RUNNING
            DbFlowRunStatus.completed -> FlowRun.FlowRunStatus.FLOW_RUN_STATUS_COMPLETED
            DbFlowRunStatus.failed -> FlowRun.FlowRunStatus.FLOW_RUN_STATUS_FAILED
            null -> FlowRun.FlowRunStatus.FLOW_RUN_STATUS_UNSPECIFIED
        }
    }
}
