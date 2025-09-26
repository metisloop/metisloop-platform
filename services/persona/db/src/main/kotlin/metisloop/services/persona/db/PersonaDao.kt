package metisloop.services.persona.db

import java.time.OffsetDateTime
import metisloop.services.persona.db.tables.records.PersonasRecord
import metisloop.services.persona.db.tables.references.PERSONAS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class PersonaDao(dslContext: DSLContext) : Dao(dslContext) {

    fun insert(
        orgId: String,
        name: String,
        description: String?,
        avatarUrl: String?,
        personaId: String,
    ) = withTransactionReturning {
        it.insertInto(PERSONAS)
            .set(PERSONAS.ORG_ID, orgId)
            .set(PERSONAS.PERSONA_ID, personaId)
            .set(PERSONAS.NAME, name)
            .set(PERSONAS.DESCRIPTION, description)
            .set(PERSONAS.AVATAR_URL, avatarUrl)
            .execute()

        personaId
    }

    fun findById(id: Int): PersonasRecord? {
        return dslContext.selectFrom(PERSONAS).where(PERSONAS.ID.eq(id)).fetchOne()
    }

    fun findByPersonaId(personaId: String): PersonasRecord? {
        return dslContext.selectFrom(PERSONAS).where(PERSONAS.PERSONA_ID.eq(personaId)).fetchOne()
    }

    fun findAllByOrgId(orgId: String): List<PersonasRecord> {
        return dslContext
            .selectFrom(PERSONAS)
            .where(PERSONAS.ORG_ID.eq(orgId))
            .orderBy(PERSONAS.CREATED_AT.desc())
            .fetch()
    }

    fun findByName(name: String): List<PersonasRecord> {
        return dslContext
            .selectFrom(PERSONAS)
            .where(PERSONAS.NAME.eq(name))
            .orderBy(PERSONAS.CREATED_AT.desc())
            .fetch()
    }

    fun update(
        id: Int,
        name: String? = null,
        description: String? = null,
        avatarUrl: String? = null,
    ) = withTransaction {
        val query = it.update(PERSONAS).set(PERSONAS.UPDATED_AT, OffsetDateTime.now())

        name?.let { n -> query.set(PERSONAS.NAME, n) }
        description?.let { d -> query.set(PERSONAS.DESCRIPTION, d) }
        avatarUrl?.let { a -> query.set(PERSONAS.AVATAR_URL, a) }

        query.where(PERSONAS.ID.eq(id)).execute()
    }

    fun updateByPersonaId(
        personaId: String,
        name: String? = null,
        description: String? = null,
        avatarUrl: String? = null,
    ) = withTransaction {
        val query = it.update(PERSONAS).set(PERSONAS.UPDATED_AT, OffsetDateTime.now())

        name?.let { n -> query.set(PERSONAS.NAME, n) }
        description?.let { d -> query.set(PERSONAS.DESCRIPTION, d) }
        avatarUrl?.let { a -> query.set(PERSONAS.AVATAR_URL, a) }

        query.where(PERSONAS.PERSONA_ID.eq(personaId)).execute()
    }

    fun delete(id: Int) = withTransaction {
        it.deleteFrom(PERSONAS).where(PERSONAS.ID.eq(id)).execute()
    }

    fun deleteByPersonaId(personaId: String) = withTransaction {
        it.deleteFrom(PERSONAS).where(PERSONAS.PERSONA_ID.eq(personaId)).execute()
    }
}
