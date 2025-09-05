package metisloop.gateways.metis.app.api.persona

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.MetisConst
import metisloop.gateways.metis.api.GetPersonaRequest
import metisloop.gateways.metis.api.ListPersonasRequest
import metisloop.gateways.metis.api.getPersonaResponse
import metisloop.gateways.metis.api.listPersonasResponse
import metisloop.services.persona.api.PersonaServiceClient
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class PersonaReadGateway(private val personaClient: PersonaServiceClient) : BaseVerticle() {

    override fun resolveAddress(config: JsonObject): String {
        return MetisConst.VerticleAddress.READ_PERSONA_ADDRESS
    }

    @MessageHandler
    suspend fun onGetPersonaRequest(message: Message<GetPersonaRequest>) {
        val request = message.body()
        logInfo("Received request to get persona: $request")
        val response =
            personaClient.getPersona(
                metisloop.services.persona.api.getPersonaRequest { this.id = request.id }
            )
        message.reply(
            getPersonaResponse {
                this.status = response.status
                if (response.hasPersona()) {
                    this.persona = asGatewayPersona(response.persona)
                }
            }
        )
    }

    @MessageHandler
    suspend fun onListPersonasRequest(message: Message<ListPersonasRequest>) {
        val request = message.body()
        logInfo("Received request to list persona: $request")
        val response =
            personaClient.listPersona(metisloop.services.persona.api.listPersonasRequest {})
        message.reply(
            listPersonasResponse {
                this.status = response.status
                this.personas.addAll(response.personasList.map { asGatewayPersona(it) })
            }
        )
    }
}
