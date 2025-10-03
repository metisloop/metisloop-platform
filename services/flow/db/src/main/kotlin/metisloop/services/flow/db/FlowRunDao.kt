package metisloop.services.flow.db

import java.time.OffsetDateTime
import metisloop.services.flow.db.enums.FlowRunStatus
import metisloop.services.flow.db.tables.records.FlowRunsRecord
import metisloop.services.flow.db.tables.references.FLOW_RUNS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class FlowRunDao(dslContext: DSLContext) : Dao(dslContext) {

    fun findAll(): List<FlowRunsRecord> {
        return dslContext.selectFrom(FLOW_RUNS).orderBy(FLOW_RUNS.STARTED_AT.desc()).fetch()
    }

    fun findById(id: Int): FlowRunsRecord? {
        return dslContext.selectFrom(FLOW_RUNS).where(FLOW_RUNS.ID.eq(id)).fetchOne()
    }

    fun findByFlowRunId(flowRunId: String): FlowRunsRecord? {
        return dslContext
            .selectFrom(FLOW_RUNS)
            .where(FLOW_RUNS.FLOW_RUN_ID.eq(flowRunId))
            .fetchOne()
    }

    fun findByFlowId(flowId: String): List<FlowRunsRecord> {
        return dslContext
            .selectFrom(FLOW_RUNS)
            .where(FLOW_RUNS.FLOW_ID.eq(flowId))
            .orderBy(FLOW_RUNS.STARTED_AT.desc())
            .fetch()
    }

    fun findByFlowIds(flowIds: List<String>): List<FlowRunsRecord> {
        return dslContext
            .selectFrom(FLOW_RUNS)
            .where(FLOW_RUNS.FLOW_ID.`in`(flowIds))
            .orderBy(FLOW_RUNS.STARTED_AT.desc())
            .fetch()
    }

    fun findByRef(ref: String): List<FlowRunsRecord> {
        return dslContext
            .selectFrom(FLOW_RUNS)
            .where(FLOW_RUNS.EXTERNAL_REFERENCE.eq(ref))
            .orderBy(FLOW_RUNS.STARTED_AT.desc())
            .fetch()
    }

    fun findRunningFlowRuns(): List<FlowRunsRecord> {
        return dslContext
            .selectFrom(FLOW_RUNS)
            .where(FLOW_RUNS.STATUS.eq(FlowRunStatus.running))
            .orderBy(FLOW_RUNS.STARTED_AT.desc())
            .fetch()
    }

    fun findCompletedFlowRuns(): List<FlowRunsRecord> {
        return dslContext
            .selectFrom(FLOW_RUNS)
            .where(FLOW_RUNS.STATUS.eq(FlowRunStatus.completed))
            .orderBy(FLOW_RUNS.COMPLETED_AT.desc())
            .fetch()
    }

    fun findByStatus(status: FlowRunStatus): List<FlowRunsRecord> {
        return dslContext
            .selectFrom(FLOW_RUNS)
            .where(FLOW_RUNS.STATUS.eq(status))
            .orderBy(FLOW_RUNS.STARTED_AT.desc())
            .fetch()
    }

    fun insert(
        flowId: String,
        flowRunId: String,
        flowName: String,
        status: FlowRunStatus = FlowRunStatus.queued,
        startedAt: OffsetDateTime = OffsetDateTime.now(),
        ref: String? = null,
        suspendOnInput: Boolean = false,
    ) = withTransaction {
        it.insertInto(FLOW_RUNS)
            .set(FLOW_RUNS.FLOW_ID, flowId)
            .set(FLOW_RUNS.FLOW_RUN_ID, flowRunId)
            .set(FLOW_RUNS.FLOW_NAME, flowName)
            .set(FLOW_RUNS.STATUS, status)
            .set(FLOW_RUNS.STARTED_AT, startedAt)
            .set(FLOW_RUNS.EXTERNAL_REFERENCE, ref)
            .set(FLOW_RUNS.SUSPEND_ON_INPUT, suspendOnInput)
            .execute()
    }

    fun updateByFlowRunId(flowRunId: String, timestamp: OffsetDateTime) = withTransaction {
        it.update(FLOW_RUNS)
            .set(FLOW_RUNS.UPDATED_AT, timestamp)
            .where(FLOW_RUNS.FLOW_RUN_ID.eq(flowRunId))
            .execute()
    }

    fun updateStatus(
        flowRunId: String,
        status: FlowRunStatus,
        timestamp: OffsetDateTime = OffsetDateTime.now(),
    ) = withTransaction {
        it.update(FLOW_RUNS)
            .set(FLOW_RUNS.STATUS, status)
            .set(FLOW_RUNS.UPDATED_AT, timestamp)
            .where(FLOW_RUNS.FLOW_RUN_ID.eq(flowRunId))
            .execute()
    }

    fun markCompleted(flowRunId: String, completedAt: OffsetDateTime = OffsetDateTime.now()) =
        withTransaction {
            it.update(FLOW_RUNS)
                .set(FLOW_RUNS.STATUS, FlowRunStatus.completed)
                .set(FLOW_RUNS.UPDATED_AT, OffsetDateTime.now())
                .set(FLOW_RUNS.COMPLETED_AT, completedAt)
                .where(FLOW_RUNS.FLOW_RUN_ID.eq(flowRunId))
                .execute()
        }

    fun markFailed(flowRunId: String, timestamp: OffsetDateTime = OffsetDateTime.now()) =
        withTransaction {
            it.update(FLOW_RUNS)
                .set(FLOW_RUNS.STATUS, FlowRunStatus.failed)
                .set(FLOW_RUNS.UPDATED_AT, timestamp)
                .where(FLOW_RUNS.FLOW_RUN_ID.eq(flowRunId))
                .execute()
        }

    fun markRunning(flowRunId: String, timestamp: OffsetDateTime = OffsetDateTime.now()) =
        withTransaction {
            it.update(FLOW_RUNS)
                .set(FLOW_RUNS.STATUS, FlowRunStatus.running)
                .set(FLOW_RUNS.UPDATED_AT, timestamp)
                .where(FLOW_RUNS.FLOW_RUN_ID.eq(flowRunId))
                .execute()
        }

    fun deleteByFlowRunId(flowRunId: String) = withTransaction {
        it.deleteFrom(FLOW_RUNS).where(FLOW_RUNS.FLOW_RUN_ID.eq(flowRunId)).execute()
    }

    fun deleteByFlowId(flowId: String) = withTransaction {
        it.deleteFrom(FLOW_RUNS).where(FLOW_RUNS.FLOW_ID.eq(flowId)).execute()
    }
}
