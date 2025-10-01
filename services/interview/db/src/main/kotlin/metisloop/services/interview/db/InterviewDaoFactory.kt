package metisloop.services.interview.db

import metisloop.shared.lib.db.DaoFactory
import org.jooq.DSLContext

class InterviewDaoFactory(dslContext: DSLContext) : DaoFactory(dslContext) {

    fun createInterviewSessionDao() = InterviewSessionDao(context())

    fun createInterviewPersonaDao() = InterviewPersonaDao(context())

    fun createInterviewMessageDao() = InterviewMessageDao(context())
}
