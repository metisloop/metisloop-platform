package metisloop.services.persona.db

import metisloop.shared.lib.db.DaoFactory
import org.jooq.DSLContext

class PersonaDaoFactory(dslContext: DSLContext) : DaoFactory(dslContext) {

    fun createPersonaDao() = PersonaDao(context())

    fun createTraitDao() = TraitDao(context())
}
