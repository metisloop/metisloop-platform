package metisloop.services.persona.app.api

import metisloop.services.persona.api.Traits
import metisloop.services.persona.db.enums.Trait

object TraitMapper {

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
}
