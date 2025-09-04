package metisloop.services.persona.app.db

import metisloop.services.persona.db.tables.references.PERSONA_ as PERSONA
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class PersonaDao(dslContext: DSLContext) : Dao(dslContext) {

    fun insert(name: String) = withTransaction {
        it.insertInto(PERSONA).set(PERSONA.NAME, name).execute()
    }
}
