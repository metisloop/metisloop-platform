package metisloop.services.flow.db

import metisloop.services.flow.db.tables.records.FlowsRecord
import metisloop.services.flow.db.tables.references.FLOWS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class FlowDao(dslContext: DSLContext) : Dao(dslContext) {

    fun findAll(): List<FlowsRecord> {
        return dslContext.selectFrom(FLOWS).orderBy(FLOWS.CREATED_AT.desc()).fetch()
    }

    fun findByFlowIds(flowIds: List<String>): List<FlowsRecord> {
        return dslContext
            .selectFrom(FLOWS)
            .where(FLOWS.FLOW_ID.`in`(flowIds))
            .fetch()
    }

    fun findByFlowId(flowIds: String): List<FlowsRecord> {
        return dslContext
            .selectFrom(FLOWS)
            .where(FLOWS.FLOW_ID.eq(flowIds))
            .fetch()
    }


    fun findById(id: Int): FlowsRecord? {
        return dslContext.selectFrom(FLOWS).where(FLOWS.ID.eq(id)).fetchOne()
    }

    fun findByFlowName(flowName: String): List<FlowsRecord> {
        return dslContext
            .selectFrom(FLOWS)
            .where(FLOWS.FLOW_NAME.eq(flowName))
            .orderBy(FLOWS.CREATED_AT.desc())
            .fetch()
    }

    fun insert(flowId: String, flowName: String, flowInput: ByteArray? = null) = withTransaction {
        it.insertInto(FLOWS)
            .set(FLOWS.FLOW_ID, flowId)
            .set(FLOWS.FLOW_NAME, flowName)
            .set(FLOWS.FLOW_INPUT, flowInput)
            .execute()
    }

    fun updateFlowNameByFlowId(flowId: String, flowName: String) = withTransaction {
        it.update(FLOWS).set(FLOWS.FLOW_NAME, flowName).where(FLOWS.FLOW_ID.eq(flowId)).execute()
    }

    fun updateFlowInputByFlowId(flowId: String, flowInput: ByteArray) = withTransaction {
        it.update(FLOWS).set(FLOWS.FLOW_INPUT, flowInput).where(FLOWS.FLOW_ID.eq(flowId)).execute()
    }

    fun deleteByFlowId(flowId: String) = withTransaction {
        // Flow runs will be deleted automatically due to CASCADE constraint
        it.deleteFrom(FLOWS).where(FLOWS.FLOW_ID.eq(flowId)).execute()
    }
}
