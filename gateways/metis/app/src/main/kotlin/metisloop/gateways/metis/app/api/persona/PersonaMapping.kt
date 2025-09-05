package metisloop.gateways.metis.app.api.persona

import metisloop.gateways.metis.api.persona
import metisloop.services.persona.api.Persona as ServicePersona
import metisloop.services.persona.api.Traits as ServiceTraits

fun asGatewayPersona(persona: ServicePersona)  =
    persona {
        this.id = persona.id
        this.name = persona.name
        this.role = persona.role
        this.traits.addAll()
    }

fun asGatewayTrait(trait: metisloop.services.persona.api.Traits) =
    metisloop.gateways.metis.api.trait {
        this.id = trait.id
        this.name = trait.name
        this.value = trait.value
    }