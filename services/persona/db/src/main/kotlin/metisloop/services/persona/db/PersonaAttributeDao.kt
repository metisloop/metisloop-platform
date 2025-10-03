package metisloop.services.persona.db

import metisloop.services.persona.db.enums.CreatedByType
import metisloop.services.persona.db.tables.records.PersonaAttributesRecord
import metisloop.services.persona.db.tables.references.PERSONA_ATTRIBUTES
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class PersonaAttributeDao(dslContext: DSLContext) : Dao(dslContext) {

    fun insertBatch(personaId: String, attributes: List<PersonaAttributeData>) = withTransaction {
        attributes.forEach { attribute ->
            it.insertInto(PERSONA_ATTRIBUTES)
                .set(PERSONA_ATTRIBUTES.PERSONA_ID, personaId)
                .set(PERSONA_ATTRIBUTES.ATTRIBUTE_NAME, attribute.attribute)
                .set(PERSONA_ATTRIBUTES.WEIGHT, attribute.weight)
                .set(PERSONA_ATTRIBUTES.CREATED_BY, attribute.createdBy)
                .execute()
        }
    }

    fun findByPersonaId(personaId: String): List<PersonaAttributesRecord> {
        return dslContext
            .selectFrom(PERSONA_ATTRIBUTES)
            .where(PERSONA_ATTRIBUTES.PERSONA_ID.eq(personaId))
            .fetch()
    }

    fun deleteByPersonaId(personaId: String) = withTransaction {
        it.deleteFrom(PERSONA_ATTRIBUTES)
            .where(PERSONA_ATTRIBUTES.PERSONA_ID.eq(personaId))
            .execute()
    }

    fun updateAttributes(personaId: String, attributes: List<PersonaAttributeData>) =
        withTransaction {
            deleteByPersonaId(personaId)
            insertBatch(personaId, attributes)
        }

    data class PersonaAttributeData(
        val attribute: String,
        val weight: Int,
        val createdBy: CreatedByType,
    )
}
