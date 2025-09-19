package metisloop.gateways.metis.app.api.persona

import metisloop.gateways.metis.api.Trait
import metisloop.gateways.metis.api.persona
import metisloop.services.persona.api.Persona as ServicePersona
import metisloop.services.persona.api.Trait as ServiceTrait

fun asGatewayPersona(persona: ServicePersona) = persona {
    this.id = persona.id
    this.orgId = persona.orgId
    this.name = persona.name
    this.role = persona.role
    this.traits.addAll(persona.traitsList.map { asGatewayTrait(it) })
    this.createdAt = persona.createdAt
    this.updatedAt = persona.updatedAt
}

fun asGatewayTrait(trait: ServiceTrait) =
    when (trait) {
        ServiceTrait.TRAIT_UNSPECIFIED -> Trait.TRAIT_UNSPECIFIED
        ServiceTrait.TRAIT_TECH_SAVVY -> Trait.TRAIT_TECH_SAVVY
        ServiceTrait.TRAIT_NOVICE -> Trait.TRAIT_NOVICE
        ServiceTrait.TRAIT_CURIOUS -> Trait.TRAIT_CURIOUS
        ServiceTrait.UNRECOGNIZED -> Trait.UNRECOGNIZED
    }

fun asServiceTrait(trait: Trait) =
    when (trait) {
        Trait.TRAIT_UNSPECIFIED -> ServiceTrait.TRAIT_UNSPECIFIED
        Trait.TRAIT_TECH_SAVVY -> ServiceTrait.TRAIT_TECH_SAVVY
        Trait.TRAIT_NOVICE -> ServiceTrait.TRAIT_NOVICE
        Trait.TRAIT_CURIOUS -> ServiceTrait.TRAIT_CURIOUS
        Trait.UNRECOGNIZED -> ServiceTrait.UNRECOGNIZED
    }
