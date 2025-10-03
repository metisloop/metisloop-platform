package metisloop.services.persona.api

import io.vertx.core.MultiMap
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.shared.lib.app.AppClient

class PersonaServiceClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject =
        config.getJsonObject("services").getJsonObject("persona")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private val personaService: PersonaServiceGrpc.PersonaServiceBlockingStub =
        PersonaServiceGrpc.newBlockingStub(channel)

    fun createPersona(busHeaders: MultiMap, request: CreatePersonaRequest): CreatePersonaResponse =
        withBlockingRetry {
            withHeaders(personaService, busHeaders).createPersona(request)
        }

    fun getPersona(busHeaders: MultiMap, request: GetPersonaRequest): GetPersonaResponse =
        withBlockingRetry {
            withHeaders(personaService, busHeaders).getPersona(request)
        }

    fun updatePersona(busHeaders: MultiMap, request: UpdatePersonaRequest): UpdatePersonaResponse =
        withBlockingRetry {
            withHeaders(personaService, busHeaders).updatePersona(request)
        }

    fun listPersonas(busHeaders: MultiMap, request: ListPersonasRequest): ListPersonasResponse =
        withBlockingRetry {
            withHeaders(personaService, busHeaders).listPersonas(request)
        }

    fun generateAttributes(
        busHeaders: MultiMap,
        request: GenerateAttributesRequest,
    ): GenerateAttributesResponse = withBlockingRetry {
        withHeaders(personaService, busHeaders).generateAttributes(request)
    }

    fun generateWeights(
        busHeaders: MultiMap,
        request: GenerateWeightsRequest,
    ): GenerateWeightsResponse = withBlockingRetry {
        withHeaders(personaService, busHeaders).generateWeights(request)
    }

    fun generateSummary(
        busHeaders: MultiMap,
        request: GenerateSummaryRequest,
    ): GenerateSummaryResponse = withBlockingRetry {
        withHeaders(personaService, busHeaders).generateSummary(request)
    }

    fun getPersonaPrompt(
        busHeaders: MultiMap,
        request: GetPersonaPromptRequest,
    ): GetPersonaPromptResponse = withBlockingRetry {
        withHeaders(personaService, busHeaders).getPersonaPrompt(request)
    }
}
