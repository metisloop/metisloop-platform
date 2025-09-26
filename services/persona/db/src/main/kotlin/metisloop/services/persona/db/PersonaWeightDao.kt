package metisloop.services.persona.db

import metisloop.services.persona.db.tables.records.PersonaWeightsRecord
import metisloop.services.persona.db.tables.references.PERSONA_WEIGHTS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class PersonaWeightDao(dslContext: DSLContext) : Dao(dslContext) {

    fun insertBatch(personaId: String, weights: List<PersonaWeightData>) = withTransaction {
        weights.forEach { weight ->
            it.insertInto(PERSONA_WEIGHTS)
                .set(PERSONA_WEIGHTS.PERSONA_ID, personaId)
                .set(PERSONA_WEIGHTS.NAME, weight.name)
                .set(PERSONA_WEIGHTS.DESCRIPTION, weight.description)
                .set(PERSONA_WEIGHTS.WEIGHT, weight.weight)
                .execute()
        }
    }

    fun findByPersonaId(personaId: String): List<PersonaWeightsRecord> {
        return dslContext
            .selectFrom(PERSONA_WEIGHTS)
            .where(PERSONA_WEIGHTS.PERSONA_ID.eq(personaId))
            .fetch()
    }

    fun deleteByPersonaId(personaId: String) = withTransaction {
        it.deleteFrom(PERSONA_WEIGHTS).where(PERSONA_WEIGHTS.PERSONA_ID.eq(personaId)).execute()
    }

    fun updateWeights(personaId: String, weights: List<PersonaWeightData>) = withTransaction {
        deleteByPersonaId(personaId)
        insertBatch(personaId, weights)
    }

    data class PersonaWeightData(val name: String, val description: String?, val weight: Int)
}
