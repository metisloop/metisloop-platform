package metisloop.services.persona.api

import metisloop.shared.proto.ext.requireSuccess

class PersonaService(private val client: PersonaServiceClient) {

    fun createPersona(name: String, role: String, traits: List<Trait>): String {
        val response =
            client.createPersona(
                createPersonaRequest {
                    this.name = name
                    this.role = role
                    this.traits.addAll(traits)
                }
            )
        response.status.requireSuccess("CreatePersona failed")
        return response.persona.id
    }
}
