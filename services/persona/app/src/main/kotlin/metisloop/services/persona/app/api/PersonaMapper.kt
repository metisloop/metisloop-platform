package metisloop.services.persona.app.api

import metisloop.services.persona.api.Traits
import metisloop.services.persona.api.persona
import metisloop.services.persona.db.enums.Trait
import metisloop.services.persona.db.tables.records.PersonasRecord
import metisloop.shared.lib.ext.asProtoTimestamp

object PersonaMapper {

    fun fromProto(protoTrait: Traits): Trait? {
        return when (protoTrait) {
            Traits.TRAITS_TECH_SAVVY -> Trait.tech_savvy
            Traits.TRAITS_NOVICE -> Trait.novice
            Traits.TRAITS_CURIOUS -> Trait.curious
            Traits.TRAITS_UNSPECIFIED -> null
            else -> null
        }
    }

    fun toProto(dbTrait: Trait): Traits {
        return when (dbTrait) {
            Trait.tech_savvy -> Traits.TRAITS_TECH_SAVVY
            Trait.novice -> Traits.TRAITS_NOVICE
            Trait.curious -> Traits.TRAITS_CURIOUS
        }
    }

    fun fromProtoList(protoTraits: List<Traits>): List<Trait> {
        return protoTraits.mapNotNull { fromProto(it) }
    }

    fun toProtoList(dbTraits: List<Trait>): List<Traits> {
        return dbTraits.map { toProto(it) }
    }

    fun toProtoPersona(record: PersonasRecord, traits: List<Trait>) = persona {
        this.id = record.personaId?.toString() ?: ""
        this.name = record.name ?: ""
        this.role = record.role ?: ""
        this.traits.addAll(toProtoList(traits))
        record.createdAt?.let { timestamp -> this.createdAt = timestamp.asProtoTimestamp() }
        record.updatedAt?.let { timestamp -> this.updatedAt = timestamp.asProtoTimestamp() }
    }
}
