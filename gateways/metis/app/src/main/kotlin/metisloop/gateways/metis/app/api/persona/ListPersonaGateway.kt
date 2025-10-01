package metisloop.gateways.metis.app.api.persona

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.persona.ListPersonasRequest
import metisloop.gateways.metis.api.persona.listPersonasResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.persona.api.listPersonasRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ListPersonaGateway(context: MetisContext) : BaseVerticle() {

    private val personaClient = context.personaServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.PersonaAddress.LIST_PERSONAS_ADDRESS)
    }

    @MessageHandler
    suspend fun onListPersonasRequest(message: Message<ListPersonasRequest>) {
        val request = message.body()
        logInfo("Received request to list persona: $request")
        val response =
            personaClient.listPersonas(
                message.headers(),
                listPersonasRequest { this.orgId = request.orgId },
            )
        message.reply(
            listPersonasResponse {
                this.status = response.status
                this.personas.addAll(response.personasList.map { asGatewayPersona(it) })
            }
        )
    }
}
