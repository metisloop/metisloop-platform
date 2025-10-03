package metisloop.gateways.metis.app.api.persona

import metisloop.gateways.metis.api.persona.Attribute
import metisloop.gateways.metis.api.persona.PersonaStatus
import metisloop.gateways.metis.api.persona.PersonaWeight
import metisloop.gateways.metis.api.persona.attribute
import metisloop.gateways.metis.api.persona.persona
import metisloop.gateways.metis.api.persona.personaWeight
import metisloop.services.persona.api.Attribute as ServiceAttribute
import metisloop.services.persona.api.Persona as ServicePersona
import metisloop.services.persona.api.PersonaStatus as ServicePersonaStatus
import metisloop.services.persona.api.PersonaWeight as ServicePersonaWeight

fun asGatewayPersona(persona: ServicePersona) = persona {
    this.id = persona.id
    this.orgId = persona.orgId
    this.name = persona.name
    this.description = persona.description
    this.weights.addAll(persona.weightsList.map { asGatewayPersonaWeight(it) })
    this.attributes.addAll(persona.attributesList.map { asGatewayAttribute(it) })
    this.generatedSummary = persona.generatedSummary
    if (persona.hasExtendedSummary()) {
        this.extendedSummary = persona.extendedSummary
    }
    this.status = asGatewayPersonaStatus(persona.status)
    this.createdAt = persona.createdAt
    this.updatedAt = persona.updatedAt
}

fun asGatewayPersonaWeight(weight: ServicePersonaWeight) = personaWeight {
    this.name = weight.name
    this.description = weight.description
    this.weight = weight.weight
}

fun asGatewayAttribute(attribute: ServiceAttribute) = attribute {
    this.attribute = attribute.attribute
    this.weight = attribute.weight
}

fun asGatewayCreatedBy(createdBy: ServiceAttribute.CreateBy) =
    when (createdBy) {
        ServiceAttribute.CreateBy.CREATED_BY_UNSPECIFIED ->
            Attribute.CreateBy.CREATED_BY_UNSPECIFIED
        ServiceAttribute.CreateBy.CREATED_BY_SYSTEM -> Attribute.CreateBy.CREATED_BY_SYSTEM
        ServiceAttribute.CreateBy.CREATED_BY_USER -> Attribute.CreateBy.CREATED_BY_USER
        ServiceAttribute.CreateBy.UNRECOGNIZED -> Attribute.CreateBy.UNRECOGNIZED
    }

fun asServicePersonaWeight(weight: PersonaWeight) =
    metisloop.services.persona.api.personaWeight {
        this.name = weight.name
        this.description = weight.description
        this.weight = weight.weight
    }

fun asServiceAttribute(attribute: Attribute) =
    metisloop.services.persona.api.attribute {
        this.attribute = attribute.attribute
        this.weight = attribute.weight
    }

fun asServiceCreatedBy(createdBy: Attribute.CreateBy) =
    when (createdBy) {
        Attribute.CreateBy.CREATED_BY_UNSPECIFIED ->
            ServiceAttribute.CreateBy.CREATED_BY_UNSPECIFIED
        Attribute.CreateBy.CREATED_BY_SYSTEM -> ServiceAttribute.CreateBy.CREATED_BY_SYSTEM
        Attribute.CreateBy.CREATED_BY_USER -> ServiceAttribute.CreateBy.CREATED_BY_USER
        Attribute.CreateBy.UNRECOGNIZED -> ServiceAttribute.CreateBy.UNRECOGNIZED
    }

fun asGatewayPersonaStatus(status: ServicePersonaStatus) =
    when (status) {
        ServicePersonaStatus.PERSONA_STATUS_ACTIVATED -> PersonaStatus.PERSONA_STATUS_ACTIVATED
        ServicePersonaStatus.PERSONA_STATUS_DEACTIVATED -> PersonaStatus.PERSONA_STATUS_DEACTIVATED
        ServicePersonaStatus.PERSONA_STATUS_UNSPECIFIED -> PersonaStatus.PERSONA_STATUS_UNSPECIFIED
        ServicePersonaStatus.UNRECOGNIZED -> PersonaStatus.UNRECOGNIZED
    }

fun asServicePersonaStatus(status: PersonaStatus) =
    when (status) {
        PersonaStatus.PERSONA_STATUS_ACTIVATED -> ServicePersonaStatus.PERSONA_STATUS_ACTIVATED
        PersonaStatus.PERSONA_STATUS_DEACTIVATED -> ServicePersonaStatus.PERSONA_STATUS_DEACTIVATED
        PersonaStatus.PERSONA_STATUS_UNSPECIFIED -> ServicePersonaStatus.PERSONA_STATUS_UNSPECIFIED
        PersonaStatus.UNRECOGNIZED -> ServicePersonaStatus.UNRECOGNIZED
    }
