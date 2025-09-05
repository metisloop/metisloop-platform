package metisloop.gateways.metis.api

import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.shared.api.client.AppClient

class MetisGatewayClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject = config.getJsonObject("gateways").getJsonObject("metis")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private val personaService: PersonaServiceGrpc.PersonaServiceBlockingStub =
        PersonaServiceGrpc.newBlockingStub(channel)

    fun createPersona(request: CreatePersonaRequest): CreatePersonaResponse =
        personaService.createPersona(request)

    fun gateway() = MetisGateway(this)
}
