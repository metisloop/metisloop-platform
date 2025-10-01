package metisloop.services.interview.db

import metisloop.services.interview.db.tables.records.InterviewSessionsRecord
import metisloop.services.interview.db.tables.references.INTERVIEW_SESSIONS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class InterviewSessionDao(dslContext: DSLContext) : Dao(dslContext) {

    fun insert(
        orgId: String,
        sessionId: String,
        flowId: String,
        flowRunId: String,
        moderatorId: String,
    ): InterviewSessionsRecord = withTransactionReturning {
        it.insertInto(INTERVIEW_SESSIONS)
            .set(INTERVIEW_SESSIONS.ORG_ID, orgId)
            .set(INTERVIEW_SESSIONS.SESSION_ID, sessionId)
            .set(INTERVIEW_SESSIONS.FLOW_ID, flowId)
            .set(INTERVIEW_SESSIONS.FLOW_RUN_ID, flowRunId)
            .set(INTERVIEW_SESSIONS.MODERATOR_ID, moderatorId)
            .returning()
            .fetchOne()!!
    }

    fun findBySessionId(sessionId: String): InterviewSessionsRecord? {
        return dslContext
            .selectFrom(INTERVIEW_SESSIONS)
            .where(INTERVIEW_SESSIONS.SESSION_ID.eq(sessionId))
            .fetchOne()
    }

    fun findByOrgId(orgId: String): List<InterviewSessionsRecord> {
        return dslContext
            .selectFrom(INTERVIEW_SESSIONS)
            .where(INTERVIEW_SESSIONS.ORG_ID.eq(orgId))
            .orderBy(INTERVIEW_SESSIONS.CREATED_AT.desc())
            .fetch()
    }
}
