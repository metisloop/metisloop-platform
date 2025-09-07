package metisloop.gateways.metis.api

import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.shared.proto.client.AppClient

class MetisGatewayClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject = config.getJsonObject("gateways").getJsonObject("metis")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private val personaGateway: PersonaGatewayGrpc.PersonaGatewayBlockingStub =
        PersonaGatewayGrpc.newBlockingStub(channel)

    fun createPersona(request: CreatePersonaRequest): CreatePersonaResponse =
        personaGateway.createPersona(request)

    fun getPersona(request: GetPersonaRequest): GetPersonaResponse =
        personaGateway.getPersona(request)

    fun deletePersona(request: DeletePersonaRequest): DeletePersonaResponse =
        personaGateway.deletePersona(request)

    fun listPersonas(request: ListPersonasRequest): ListPersonasResponse =
        personaGateway.listPersonas(request)
}
