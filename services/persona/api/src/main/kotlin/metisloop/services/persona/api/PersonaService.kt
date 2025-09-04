package metisloop.services.persona.api

import metisloop.shared.api.ext.requireSuccess

class PersonaService(private val client: PersonaServiceClient) {

    fun createPersona(name: String): String {
        val response = client.createPersona(createPersonaRequest { this.name = name })
        response.status.requireSuccess("CreatePersona failed")
        return response.persona.id
    }
}
