package metisloop.services.flow.db

import java.time.OffsetDateTime
import metisloop.services.flow.db.tables.records.FlowRunInputsRecord
import metisloop.services.flow.db.tables.references.FLOW_RUN_INPUTS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class FlowRunInputsDao(dslContext: DSLContext) : Dao(dslContext) {

    fun findAll(): List<FlowRunInputsRecord> {
        return dslContext
            .selectFrom(FLOW_RUN_INPUTS)
            .orderBy(FLOW_RUN_INPUTS.CREATED_AT.desc())
            .fetch()
    }

    fun findById(id: Int): FlowRunInputsRecord? {
        return dslContext.selectFrom(FLOW_RUN_INPUTS).where(FLOW_RUN_INPUTS.ID.eq(id)).fetchOne()
    }

    fun findByFlowRunId(flowRunId: String): List<FlowRunInputsRecord> {
        return dslContext
            .selectFrom(FLOW_RUN_INPUTS)
            .where(FLOW_RUN_INPUTS.FLOW_RUN_ID.eq(flowRunId))
            .orderBy(FLOW_RUN_INPUTS.CREATED_AT.asc())
            .fetch()
    }

    fun findPendingByFlowRunId(flowRunId: String): List<FlowRunInputsRecord> {
        return dslContext
            .selectFrom(FLOW_RUN_INPUTS)
            .where(FLOW_RUN_INPUTS.FLOW_RUN_ID.eq(flowRunId))
            .and(FLOW_RUN_INPUTS.PENDING.eq(true))
            .orderBy(FLOW_RUN_INPUTS.CREATED_AT.asc())
            .fetch()
    }

    fun findByFlowRunIdAndInputId(flowRunId: String, inputId: String): FlowRunInputsRecord? {
        return dslContext
            .selectFrom(FLOW_RUN_INPUTS)
            .where(FLOW_RUN_INPUTS.FLOW_RUN_ID.eq(flowRunId))
            .and(FLOW_RUN_INPUTS.INPUT_ID.eq(inputId))
            .fetchOne()
    }

    fun findByFlowId(flowId: String): List<FlowRunInputsRecord> {
        return dslContext
            .selectFrom(FLOW_RUN_INPUTS)
            .where(FLOW_RUN_INPUTS.FLOW_ID.eq(flowId))
            .orderBy(FLOW_RUN_INPUTS.CREATED_AT.desc())
            .fetch()
    }

    fun countPendingByFlowRunId(flowRunId: String): Int {
        return dslContext
            .selectCount()
            .from(FLOW_RUN_INPUTS)
            .where(FLOW_RUN_INPUTS.FLOW_RUN_ID.eq(flowRunId))
            .and(FLOW_RUN_INPUTS.PENDING.eq(true))
            .fetchOne(0, Int::class.java) ?: 0
    }

    fun insert(
        flowName: String,
        flowId: String,
        flowRunId: String,
        inputId: String,
        nodeId: String,
        createdAt: OffsetDateTime = OffsetDateTime.now(),
    ) = withTransaction {
        it.insertInto(FLOW_RUN_INPUTS)
            .set(FLOW_RUN_INPUTS.FLOW_NAME, flowName)
            .set(FLOW_RUN_INPUTS.FLOW_ID, flowId)
            .set(FLOW_RUN_INPUTS.FLOW_RUN_ID, flowRunId)
            .set(FLOW_RUN_INPUTS.INPUT_ID, inputId)
            .set(FLOW_RUN_INPUTS.NODE_ID, nodeId)
            .set(FLOW_RUN_INPUTS.PENDING, true)
            .set(FLOW_RUN_INPUTS.CREATED_AT, createdAt)
            .set(FLOW_RUN_INPUTS.UPDATED_AT, createdAt)
            .execute()
    }

    fun updateInputReceived(
        flowRunId: String,
        inputId: String,
        responseEvent: ByteArray,
        updatedAt: OffsetDateTime = OffsetDateTime.now(),
    ) = withTransaction {
        it.update(FLOW_RUN_INPUTS)
            .set(FLOW_RUN_INPUTS.PENDING, false)
            .set(FLOW_RUN_INPUTS.RESPONSE_EVENT, responseEvent)
            .set(FLOW_RUN_INPUTS.UPDATED_AT, updatedAt)
            .where(FLOW_RUN_INPUTS.FLOW_RUN_ID.eq(flowRunId))
            .and(FLOW_RUN_INPUTS.INPUT_ID.eq(inputId))
            .execute()
    }

    fun deleteById(id: Int) = withTransaction {
        it.deleteFrom(FLOW_RUN_INPUTS).where(FLOW_RUN_INPUTS.ID.eq(id)).execute()
    }

    fun deleteByFlowRunId(flowRunId: String) = withTransaction {
        it.deleteFrom(FLOW_RUN_INPUTS).where(FLOW_RUN_INPUTS.FLOW_RUN_ID.eq(flowRunId)).execute()
    }

    fun deleteByFlowId(flowId: String) = withTransaction {
        it.deleteFrom(FLOW_RUN_INPUTS).where(FLOW_RUN_INPUTS.FLOW_ID.eq(flowId)).execute()
    }
}
