package metisloop.services.persona.app.api

import metisloop.services.persona.api.Trait
import metisloop.services.persona.api.persona
import metisloop.services.persona.db.enums.Trait as DbTrait
import metisloop.services.persona.db.tables.records.PersonasRecord
import metisloop.shared.lib.ext.asProtoTimestamp

object PersonaMapper {

    fun fromProto(protoTrait: Trait): DbTrait? {
        return when (protoTrait) {
            Trait.TRAIT_TECH_SAVVY -> DbTrait.tech_savvy
            Trait.TRAIT_NOVICE -> DbTrait.novice
            Trait.TRAIT_CURIOUS -> DbTrait.curious
            Trait.TRAIT_UNSPECIFIED -> null
            else -> null
        }
    }

    fun toProto(dbTrait: DbTrait): Trait {
        return when (dbTrait) {
            DbTrait.tech_savvy -> Trait.TRAIT_TECH_SAVVY
            DbTrait.novice -> Trait.TRAIT_NOVICE
            DbTrait.curious -> Trait.TRAIT_CURIOUS
        }
    }

    fun fromProtoList(protoTraits: List<Trait>): List<DbTrait> {
        return protoTraits.mapNotNull { fromProto(it) }
    }

    fun toProtoList(dbTraits: List<DbTrait>): List<Trait> {
        return dbTraits.map { toProto(it) }
    }

    fun toProtoPersona(record: PersonasRecord, traits: List<DbTrait>) = persona {
        this.id = record.personaId?.toString() ?: ""
        this.name = record.name ?: ""
        this.role = record.role ?: ""
        this.traits.addAll(toProtoList(traits))
        record.createdAt?.let { timestamp -> this.createdAt = timestamp.asProtoTimestamp() }
        record.updatedAt?.let { timestamp -> this.updatedAt = timestamp.asProtoTimestamp() }
    }
}
