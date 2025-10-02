package metisloop.services.flow.db

import metisloop.shared.lib.db.DaoFactory
import org.jooq.DSLContext

class FlowDaoFactory(dslContext: DSLContext) : DaoFactory(dslContext) {

    fun createFlowDao() = FlowDao(context())

    fun createFlowRunsDao() = FlowRunDao(context())

    fun createFlowRunEventsDao() = FlowRunEventsDao(context())

    fun createFlowRunInputsDao() = FlowRunInputsDao(context())
}
