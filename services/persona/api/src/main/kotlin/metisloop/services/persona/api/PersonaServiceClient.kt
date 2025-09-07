package metisloop.services.persona.api

import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.shared.proto.client.AppClient

class PersonaServiceClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject =
        config.getJsonObject("services").getJsonObject("persona")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private val personaService: PersonaServiceGrpc.PersonaServiceBlockingStub =
        PersonaServiceGrpc.newBlockingStub(channel)

    fun createPersona(request: CreatePersonaRequest): CreatePersonaResponse =
        personaService.createPersona(request)

    fun getPersona(request: GetPersonaRequest): GetPersonaResponse =
        personaService.getPersona(request)

    fun deletePersona(request: DeletePersonaRequest): DeletePersonaResponse =
        personaService.deletePersona(request)

    fun listPersona(request: ListPersonasRequest): ListPersonasResponse =
        personaService.listPersonas(request)

    fun service() = PersonaService(this)
}
