package metisloop.gateways.metis.api

import metisloop.shared.api.ext.requireSuccess

class MetisGateway(private val client: MetisGatewayClient) {

    fun createPersona(name: String): String {
        val response = client.createPersona(createPersonaRequest { this.name = name })
        response.status.requireSuccess("CreatePersona failed")
        return response.persona.id
    }
}
