package metisloop.services.model.db

import metisloop.shared.lib.db.DaoFactory
import org.jooq.DSLContext

class ModelDaoFactory(dslContext: DSLContext) : DaoFactory(dslContext) {

    fun createModelCallsDao() = ModelCallsDao(context())
}
