package metisloop.services.interview.db

import java.time.OffsetDateTime
import metisloop.services.interview.db.tables.records.InterviewSessionMessagesRecord
import metisloop.services.interview.db.tables.references.INTERVIEW_SESSION_MESSAGES
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class InterviewMessageDao(dslContext: DSLContext) : Dao(dslContext) {

    fun insert(
        sessionId: String,
        senderType: String,
        senderId: String,
        message: String,
        sentAt: OffsetDateTime,
    ): InterviewSessionMessagesRecord = withTransactionReturning {
        it.insertInto(INTERVIEW_SESSION_MESSAGES)
            .set(INTERVIEW_SESSION_MESSAGES.SESSION_ID, sessionId)
            .set(INTERVIEW_SESSION_MESSAGES.SENDER_TYPE, senderType)
            .set(INTERVIEW_SESSION_MESSAGES.SENDER_ID, senderId)
            .set(INTERVIEW_SESSION_MESSAGES.MESSAGE_CONTENT, message)
            .set(INTERVIEW_SESSION_MESSAGES.SENT_AT, sentAt)
            .returning()
            .fetchOne()!!
    }

    fun findBySessionId(sessionId: String): List<InterviewSessionMessagesRecord> {
        return dslContext
            .selectFrom(INTERVIEW_SESSION_MESSAGES)
            .where(INTERVIEW_SESSION_MESSAGES.SESSION_ID.eq(sessionId))
            .orderBy(INTERVIEW_SESSION_MESSAGES.SENT_AT.asc())
            .fetch()
    }
}
