package metisloop.services.interview.db

import metisloop.services.interview.db.tables.records.InterviewSessionPersonasRecord
import metisloop.services.interview.db.tables.references.INTERVIEW_SESSION_PERSONAS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext
import org.jooq.JSONB

class InterviewPersonaDao(dslContext: DSLContext) : Dao(dslContext) {

    fun insert(
        sessionId: String,
        personaId: String,
        contextData: String,
    ): InterviewSessionPersonasRecord = withTransactionReturning {
        it.insertInto(INTERVIEW_SESSION_PERSONAS)
            .set(INTERVIEW_SESSION_PERSONAS.SESSION_ID, sessionId)
            .set(INTERVIEW_SESSION_PERSONAS.PERSONA_ID, personaId)
            .set(INTERVIEW_SESSION_PERSONAS.CONTEXT_DATA, JSONB.valueOf(contextData))
            .returning()
            .fetchOne()!!
    }

    fun findBySessionId(sessionId: String): List<InterviewSessionPersonasRecord> {
        return dslContext
            .selectFrom(INTERVIEW_SESSION_PERSONAS)
            .where(INTERVIEW_SESSION_PERSONAS.SESSION_ID.eq(sessionId))
            .orderBy(INTERVIEW_SESSION_PERSONAS.ADDED_AT.asc())
            .fetch()
    }

    fun deleteBySessionIdAndPersonaId(sessionId: String, personaId: String) =
        withTransactionReturning {
            it.deleteFrom(INTERVIEW_SESSION_PERSONAS)
                .where(
                    INTERVIEW_SESSION_PERSONAS.SESSION_ID.eq(sessionId)
                        .and(INTERVIEW_SESSION_PERSONAS.PERSONA_ID.eq(personaId))
                )
                .execute()
        }
}
