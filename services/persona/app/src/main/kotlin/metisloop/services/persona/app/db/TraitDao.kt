package metisloop.services.persona.app.db

import metisloop.services.persona.db.enums.Trait
import metisloop.services.persona.db.tables.references.PERSONA_TRAITS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class TraitDao(dslContext: DSLContext) : Dao(dslContext) {

    fun findByPersonaId(personaId: String): List<Trait> {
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

    fun addTraits(personaId: String, traits: List<Trait>) = withTransaction {
        traits.forEach { trait ->
            it.insertInto(PERSONA_TRAITS)
                .set(PERSONA_TRAITS.PERSONA_ID, personaId)
                .set(PERSONA_TRAITS.TRAIT, trait)
                .onConflictDoNothing()
                .execute()
        }
    }

    fun removeTrait(personaId: String, trait: Trait) = withTransaction {
        it.deleteFrom(PERSONA_TRAITS)
            .where(PERSONA_TRAITS.PERSONA_ID.eq(personaId))
            .and(PERSONA_TRAITS.TRAIT.eq(trait))
            .execute()
    }

    fun removeAllTraits(personaId: String) = withTransaction {
        it.deleteFrom(PERSONA_TRAITS).where(PERSONA_TRAITS.PERSONA_ID.eq(personaId)).execute()
    }

    fun replaceTraits(personaId: String, newTraits: List<Trait>) = withTransaction {
        // Remove all existing traits
        it.deleteFrom(PERSONA_TRAITS).where(PERSONA_TRAITS.PERSONA_ID.eq(personaId)).execute()

        // Add new traits
        newTraits.forEach { trait ->
            it.insertInto(PERSONA_TRAITS)
                .set(PERSONA_TRAITS.PERSONA_ID, personaId)
                .set(PERSONA_TRAITS.TRAIT, trait)
                .execute()
        }
    }
}
