package metisloop.services.persona.app.api

import metisloop.services.persona.api.Trait
import metisloop.services.persona.api.persona
import metisloop.services.persona.db.tables.records.PersonasRecord
import metisloop.shared.lib.ext.asProtoTimestamp

object PersonaMapper {

    fun fromProto(protoTrait: Trait): metisloop.services.persona.db.enums.Trait? {
        return when (protoTrait) {
            Trait.TRAIT_TECH_SAVVY -> metisloop.services.persona.db.enums.Trait.tech_savvy
            Trait.TRAIT_NOVICE -> metisloop.services.persona.db.enums.Trait.novice
            Trait.TRAIT_CURIOUS -> metisloop.services.persona.db.enums.Trait.curious
            Trait.TRAIT_UNSPECIFIED -> null
            else -> null
        }
    }

    fun toProto(dbTrait: metisloop.services.persona.db.enums.Trait): Trait {
        return when (dbTrait) {
            metisloop.services.persona.db.enums.Trait.tech_savvy -> Trait.TRAIT_TECH_SAVVY
            metisloop.services.persona.db.enums.Trait.novice -> Trait.TRAIT_NOVICE
            metisloop.services.persona.db.enums.Trait.curious -> Trait.TRAIT_CURIOUS
        }
    }

    fun fromProtoList(protoTraits: List<Trait>): List<metisloop.services.persona.db.enums.Trait> {
        return protoTraits.mapNotNull { fromProto(it) }
    }

    fun toProtoList(dbTraits: List<metisloop.services.persona.db.enums.Trait>): List<Trait> {
        return dbTraits.map { toProto(it) }
    }

    fun toProtoPersona(
        record: PersonasRecord,
        traits: List<metisloop.services.persona.db.enums.Trait>,
    ) = persona {
        this.id = record.personaId?.toString() ?: ""
        this.name = record.name ?: ""
        this.role = record.role ?: ""
        this.traits.addAll(toProtoList(traits))
        record.createdAt?.let { timestamp -> this.createdAt = timestamp.asProtoTimestamp() }
        record.updatedAt?.let { timestamp -> this.updatedAt = timestamp.asProtoTimestamp() }
    }
}
