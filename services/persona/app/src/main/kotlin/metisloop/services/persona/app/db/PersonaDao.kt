package metisloop.services.persona.app.db

import java.time.OffsetDateTime
import java.util.UUID
import metisloop.services.persona.db.enums.Trait
import metisloop.services.persona.db.tables.records.PersonasRecord
import metisloop.services.persona.db.tables.references.PERSONAS
import metisloop.services.persona.db.tables.references.PERSONA_TRAITS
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

    fun insert(
        personaId: String = UUID.randomUUID().toString(),
        name: String,
        role: String,
        traits: List<Trait> = emptyList(),
    ) = withTransactionReturning {
        it.insertInto(PERSONAS)
            .set(PERSONAS.PERSONA_ID, personaId)
            .set(PERSONAS.NAME, name)
            .set(PERSONAS.ROLE, role)
            .execute()

        traits.forEach { trait ->
            it.insertInto(PERSONA_TRAITS)
                .set(PERSONA_TRAITS.PERSONA_ID, personaId)
                .set(PERSONA_TRAITS.TRAIT, trait)
                .execute()
        }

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

    fun findTraits(personaId: String): List<Trait> {
        return dslContext
            .select(PERSONA_TRAITS.TRAIT)
            .from(PERSONA_TRAITS)
            .where(PERSONA_TRAITS.PERSONA_ID.eq(personaId))
            .fetch(PERSONA_TRAITS.TRAIT)
            .filterNotNull()
    }

    fun addTrait(personaId: String, trait: Trait) = withTransaction {
        it.insertInto(PERSONA_TRAITS)
            .set(PERSONA_TRAITS.PERSONA_ID, personaId)
            .set(PERSONA_TRAITS.TRAIT, trait)
            .onConflictDoNothing()
            .execute()
    }

    fun removeTrait(personaId: String, trait: Trait) = withTransaction {
        it.deleteFrom(PERSONA_TRAITS)
            .where(PERSONA_TRAITS.PERSONA_ID.eq(personaId))
            .and(PERSONA_TRAITS.TRAIT.eq(trait))
            .execute()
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
