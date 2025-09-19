package metisloop.services.persona.api

import io.vertx.core.MultiMap
import metisloop.shared.lib.ext.isNotFound
import metisloop.shared.lib.ext.requireSuccess

class PersonaService(private val client: PersonaServiceClient) {

    fun createPersona(
        busHeaders: MultiMap,
        name: String,
        role: String,
        traits: List<Trait>,
    ): String {
        val response =
            client.createPersona(
                busHeaders,
                createPersonaRequest {
                    this.name = name
                    this.role = role
                    this.traits.addAll(traits)
                },
            )
        response.status.requireSuccess("CreatePersona failed")
        return response.persona.id
    }

    fun fetchPersona(busHeaders: MultiMap, personaId: String): Persona? {
        val response = client.getPersona(busHeaders, getPersonaRequest { this.id = personaId })
        if (response.status.isNotFound()) {
            return null
        }
        response.status.requireSuccess("Get Persona failed for $personaId")
        return response.persona
    }
}
