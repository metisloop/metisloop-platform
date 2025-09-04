package metisloop.services.persona.app.db

import metisloop.shared.lib.db.DaoFactory
import org.jooq.DSLContext

class PersonDaoFactory(dslContext: DSLContext) : DaoFactory(dslContext) {
}