package metisloop.services.persona.app.db

import java.time.OffsetDateTime
import metisloop.services.persona.db.tables.records.PersonasRecord
import metisloop.services.persona.db.tables.references.PERSONAS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class PersonaDao(dslContext: DSLContext) : Dao(dslContext) {

    private fun <T> withTransactionReturning(action: (DSLContext) -> T): T {
        return dslContext.transactionResult { configuration ->
            val transaction = configuration.dsl()
            startTransaction(transaction)
            val result = action(transaction)
            endTransaction()
            result
        }
    }

    fun insert(name: String, role: String, personaId: String) = withTransactionReturning {
        it.insertInto(PERSONAS)
            .set(PERSONAS.PERSONA_ID, personaId)
            .set(PERSONAS.NAME, name)
            .set(PERSONAS.ROLE, role)
            .execute()

        personaId
    }

    fun findById(id: Int): PersonasRecord? {
        return dslContext.selectFrom(PERSONAS).where(PERSONAS.ID.eq(id)).fetchOne()
    }

    fun findByPersonaId(personaId: String): PersonasRecord? {
        return dslContext.selectFrom(PERSONAS).where(PERSONAS.PERSONA_ID.eq(personaId)).fetchOne()
    }

    fun findAll(): List<PersonasRecord> {
        return dslContext.selectFrom(PERSONAS).orderBy(PERSONAS.CREATED_AT.desc()).fetch()
    }

    fun findByName(name: String): List<PersonasRecord> {
        return dslContext
            .selectFrom(PERSONAS)
            .where(PERSONAS.NAME.eq(name))
            .orderBy(PERSONAS.CREATED_AT.desc())
            .fetch()
    }

    fun update(id: Int, name: String? = null, role: String? = null) = withTransaction {
        val query = it.update(PERSONAS).set(PERSONAS.UPDATED_AT, OffsetDateTime.now())

        name?.let { n -> query.set(PERSONAS.NAME, n) }
        role?.let { r -> query.set(PERSONAS.ROLE, r) }

        query.where(PERSONAS.ID.eq(id)).execute()
    }

    fun updateByPersonaId(personaId: String, name: String? = null, role: String? = null) =
        withTransaction {
            val query = it.update(PERSONAS).set(PERSONAS.UPDATED_AT, OffsetDateTime.now())

            name?.let { n -> query.set(PERSONAS.NAME, n) }
            role?.let { r -> query.set(PERSONAS.ROLE, r) }

            query.where(PERSONAS.PERSONA_ID.eq(personaId)).execute()
        }

    fun delete(id: Int) = withTransaction {
        it.deleteFrom(PERSONAS).where(PERSONAS.ID.eq(id)).execute()
    }

    fun deleteByPersonaId(personaId: String) = withTransaction {
        it.deleteFrom(PERSONAS).where(PERSONAS.PERSONA_ID.eq(personaId)).execute()
    }
}
