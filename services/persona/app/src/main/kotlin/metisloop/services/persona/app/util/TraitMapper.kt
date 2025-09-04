package metisloop.services.persona.app.util

import metisloop.services.persona.api.Traits as ProtoTraits
import metisloop.services.persona.db.enums.Trait as DbTrait

object TraitMapper {

    fun fromProto(protoTrait: ProtoTraits): DbTrait? {
        return when (protoTrait) {
            ProtoTraits.TRAITS_TECH_SAVVY -> DbTrait.tech_savvy
            ProtoTraits.TRAITS_NOVICE -> DbTrait.novice
            ProtoTraits.TRAITS_CURIOUS -> DbTrait.curious
            ProtoTraits.TRAITS_UNSPECIFIED -> null
            else -> null
        }
    }

    fun toProto(dbTrait: DbTrait): ProtoTraits {
        return when (dbTrait) {
            DbTrait.tech_savvy -> ProtoTraits.TRAITS_TECH_SAVVY
            DbTrait.novice -> ProtoTraits.TRAITS_NOVICE
            DbTrait.curious -> ProtoTraits.TRAITS_CURIOUS
        }
    }

    fun fromProtoList(protoTraits: List<ProtoTraits>): List<DbTrait> {
        return protoTraits.mapNotNull { fromProto(it) }
    }

    fun toProtoList(dbTraits: List<DbTrait>): List<ProtoTraits> {
        return dbTraits.map { toProto(it) }
    }
}
