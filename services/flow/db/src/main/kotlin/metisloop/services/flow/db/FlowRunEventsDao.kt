package metisloop.services.flow.db

import java.time.OffsetDateTime
import metisloop.services.flow.db.tables.records.FlowRunEventsRecord
import metisloop.services.flow.db.tables.references.FLOW_RUN_EVENTS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class FlowRunEventsDao(dslContext: DSLContext) : Dao(dslContext) {

    fun findAll(): List<FlowRunEventsRecord> {
        return dslContext
            .selectFrom(FLOW_RUN_EVENTS)
            .orderBy(FLOW_RUN_EVENTS.CREATED_AT.desc())
            .fetch()
    }

    fun findById(id: Int): FlowRunEventsRecord? {
        return dslContext.selectFrom(FLOW_RUN_EVENTS).where(FLOW_RUN_EVENTS.ID.eq(id)).fetchOne()
    }

    fun findByRunId(runId: String): List<FlowRunEventsRecord> {
        return dslContext
            .selectFrom(FLOW_RUN_EVENTS)
            .where(FLOW_RUN_EVENTS.RUN_ID.eq(runId))
            .orderBy(FLOW_RUN_EVENTS.SEQUENCE_NUMBER.asc())
            .fetch()
    }

    fun findByRunIdWithLimit(runId: String, limit: Int): List<FlowRunEventsRecord> {
        return dslContext
            .selectFrom(FLOW_RUN_EVENTS)
            .where(FLOW_RUN_EVENTS.RUN_ID.eq(runId))
            .orderBy(FLOW_RUN_EVENTS.SEQUENCE_NUMBER.asc())
            .limit(limit)
            .fetch()
    }

    fun findByRunIdAfter(runId: String, after: OffsetDateTime): List<FlowRunEventsRecord> {
        return dslContext
            .selectFrom(FLOW_RUN_EVENTS)
            .where(FLOW_RUN_EVENTS.RUN_ID.eq(runId))
            .and(FLOW_RUN_EVENTS.CREATED_AT.gt(after))
            .orderBy(FLOW_RUN_EVENTS.SEQUENCE_NUMBER.asc())
            .fetch()
    }

    fun findByRunIdWithEvents(runId: String): List<FlowRunEventsRecord> {
        return dslContext
            .selectFrom(FLOW_RUN_EVENTS)
            .where(FLOW_RUN_EVENTS.RUN_ID.eq(runId))
            .and(FLOW_RUN_EVENTS.EVENT_DATA.isNotNull)
            .orderBy(FLOW_RUN_EVENTS.SEQUENCE_NUMBER.asc())
            .fetch()
    }

    fun findByRunIdWithoutEvents(runId: String): List<FlowRunEventsRecord> {
        return dslContext
            .selectFrom(FLOW_RUN_EVENTS)
            .where(FLOW_RUN_EVENTS.RUN_ID.eq(runId))
            .and(FLOW_RUN_EVENTS.EVENT_DATA.isNull)
            .orderBy(FLOW_RUN_EVENTS.SEQUENCE_NUMBER.asc())
            .fetch()
    }

    fun findLastEventByRunId(runId: String): FlowRunEventsRecord? {
        return dslContext
            .selectFrom(FLOW_RUN_EVENTS)
            .where(FLOW_RUN_EVENTS.RUN_ID.eq(runId))
            .and(FLOW_RUN_EVENTS.EVENT_DATA.isNotNull)
            .orderBy(FLOW_RUN_EVENTS.SEQUENCE_NUMBER.desc())
            .limit(1)
            .fetchOne()
    }

    fun findByRunIdAfterSequence(runId: String, afterSequence: Int): List<FlowRunEventsRecord> {
        return dslContext
            .selectFrom(FLOW_RUN_EVENTS)
            .where(FLOW_RUN_EVENTS.RUN_ID.eq(runId))
            .and(FLOW_RUN_EVENTS.SEQUENCE_NUMBER.gt(afterSequence))
            .orderBy(FLOW_RUN_EVENTS.SEQUENCE_NUMBER.asc())
            .fetch()
    }

    fun countByRunId(runId: String): Int {
        return dslContext
            .selectCount()
            .from(FLOW_RUN_EVENTS)
            .where(FLOW_RUN_EVENTS.RUN_ID.eq(runId))
            .fetchOne(0, Int::class.java) ?: 0
    }

    fun insert(
        runId: String,
        sequenceNumber: Int,
        eventData: ByteArray,
        eventType: metisloop.services.flow.db.enums.EventType,
        createdAt: OffsetDateTime = OffsetDateTime.now(),
    ) = withTransaction {
        it.insertInto(FLOW_RUN_EVENTS)
            .set(FLOW_RUN_EVENTS.RUN_ID, runId)
            .set(FLOW_RUN_EVENTS.SEQUENCE_NUMBER, sequenceNumber)
            .set(FLOW_RUN_EVENTS.EVENT_DATA, eventData)
            .set(FLOW_RUN_EVENTS.EVENT_TYPE, eventType)
            .set(FLOW_RUN_EVENTS.CREATED_AT, createdAt)
            .execute()
    }

    fun insertAndReturnId(
        runId: String,
        sequenceNumber: Int,
        eventData: ByteArray,
        eventType: metisloop.services.flow.db.enums.EventType,
        createdAt: OffsetDateTime = OffsetDateTime.now(),
    ): Int? {
        return dslContext
            .insertInto(FLOW_RUN_EVENTS)
            .set(FLOW_RUN_EVENTS.RUN_ID, runId)
            .set(FLOW_RUN_EVENTS.SEQUENCE_NUMBER, sequenceNumber)
            .set(FLOW_RUN_EVENTS.EVENT_DATA, eventData)
            .set(FLOW_RUN_EVENTS.EVENT_TYPE, eventType)
            .set(FLOW_RUN_EVENTS.CREATED_AT, createdAt)
            .returning(FLOW_RUN_EVENTS.ID)
            .fetchOne()
            ?.id
    }

    fun updateEvent(id: Int, eventData: ByteArray?) = withTransaction {
        it.update(FLOW_RUN_EVENTS)
            .set(FLOW_RUN_EVENTS.EVENT_DATA, eventData)
            .where(FLOW_RUN_EVENTS.ID.eq(id))
            .execute()
    }

    fun updateEventByRunId(runId: String, eventData: ByteArray?) = withTransaction {
        it.update(FLOW_RUN_EVENTS)
            .set(FLOW_RUN_EVENTS.EVENT_DATA, eventData)
            .where(FLOW_RUN_EVENTS.RUN_ID.eq(runId))
            .execute()
    }

    fun deleteById(id: Int) = withTransaction {
        it.deleteFrom(FLOW_RUN_EVENTS).where(FLOW_RUN_EVENTS.ID.eq(id)).execute()
    }

    fun deleteByRunId(runId: String) = withTransaction {
        it.deleteFrom(FLOW_RUN_EVENTS).where(FLOW_RUN_EVENTS.RUN_ID.eq(runId)).execute()
    }

    fun deleteOldEventsBefore(before: OffsetDateTime): Int {
        return dslContext
            .deleteFrom(FLOW_RUN_EVENTS)
            .where(FLOW_RUN_EVENTS.CREATED_AT.lt(before))
            .execute()
    }

    fun deleteOldEventsForRunBefore(runId: String, before: OffsetDateTime): Int {
        return dslContext
            .deleteFrom(FLOW_RUN_EVENTS)
            .where(FLOW_RUN_EVENTS.RUN_ID.eq(runId))
            .and(FLOW_RUN_EVENTS.CREATED_AT.lt(before))
            .execute()
    }
}
