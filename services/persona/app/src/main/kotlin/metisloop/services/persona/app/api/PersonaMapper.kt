package metisloop.services.persona.app.api

import metisloop.services.persona.api.Attribute
import metisloop.services.persona.api.attribute
import metisloop.services.persona.api.persona
import metisloop.services.persona.api.personaWeight
import metisloop.services.persona.db.enums.CreatedByType
import metisloop.services.persona.db.tables.records.PersonaAttributesRecord
import metisloop.services.persona.db.tables.records.PersonaWeightsRecord
import metisloop.services.persona.db.tables.records.PersonasRecord
import metisloop.shared.lib.ext.asProtoTimestamp

object PersonaMapper {

    fun toProtoPersona(
        record: PersonasRecord,
        weights: List<PersonaWeightsRecord>,
        attributes: List<PersonaAttributesRecord>,
    ) = persona {
        this.id = record.personaId ?: ""
        this.orgId = record.orgId ?: ""
        this.name = record.name ?: ""
        this.description = record.description ?: ""
        this.avatarUrl = record.avatarUrl ?: ""
        this.weights.addAll(weights.map { toProtoPersonaWeight(it) })
        this.attributes.addAll(attributes.map { toProtoAttribute(it) })
        record.createdAt?.let { timestamp -> this.createdAt = timestamp.asProtoTimestamp() }
        record.updatedAt?.let { timestamp -> this.updatedAt = timestamp.asProtoTimestamp() }
    }

    fun toProtoPersonaWeight(record: PersonaWeightsRecord) = personaWeight {
        this.name = record.name ?: ""
        this.description = record.description ?: ""
        this.weight = record.weight ?: 0
    }

    fun toProtoAttribute(record: PersonaAttributesRecord) = attribute {
        this.attribute = record.attribute ?: ""
        this.weight = record.weight ?: 0
    }

    fun toProtoCreatedBy(dbCreatedBy: CreatedByType?): Attribute.CreateBy {
        return when (dbCreatedBy) {
            CreatedByType.system -> Attribute.CreateBy.CREATED_BY_SYSTEM
            CreatedByType.user -> Attribute.CreateBy.CREATED_BY_USER
            CreatedByType.unspecified,
            null -> Attribute.CreateBy.CREATED_BY_UNSPECIFIED
        }
    }

    fun fromProtoCreatedBy(protoCreatedBy: Attribute.CreateBy): CreatedByType {
        return when (protoCreatedBy) {
            Attribute.CreateBy.CREATED_BY_SYSTEM -> CreatedByType.system
            Attribute.CreateBy.CREATED_BY_USER -> CreatedByType.user
            Attribute.CreateBy.CREATED_BY_UNSPECIFIED -> CreatedByType.unspecified
            Attribute.CreateBy.UNRECOGNIZED -> CreatedByType.unspecified
        }
    }
}
