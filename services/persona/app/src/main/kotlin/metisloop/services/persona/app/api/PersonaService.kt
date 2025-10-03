package metisloop.services.persona.app.api

import metisloop.services.persona.api.CreatePersonaRequest
import metisloop.services.persona.api.CreatePersonaResponse
import metisloop.services.persona.api.GenerateAttributesRequest
import metisloop.services.persona.api.GenerateAttributesResponse
import metisloop.services.persona.api.GenerateSummaryRequest
import metisloop.services.persona.api.GenerateSummaryResponse
import metisloop.services.persona.api.GenerateWeightsRequest
import metisloop.services.persona.api.GenerateWeightsResponse
import metisloop.services.persona.api.GetPersonaPromptRequest
import metisloop.services.persona.api.GetPersonaPromptResponse
import metisloop.services.persona.api.GetPersonaRequest
import metisloop.services.persona.api.GetPersonaResponse
import metisloop.services.persona.api.ListPersonasRequest
import metisloop.services.persona.api.ListPersonasResponse
import metisloop.services.persona.api.PersonaServiceGrpcKt
import metisloop.services.persona.api.UpdatePersonaRequest
import metisloop.services.persona.api.UpdatePersonaResponse
import metisloop.services.persona.api.createPersonaResponse
import metisloop.services.persona.api.generateAttributesResponse
import metisloop.services.persona.api.generateSummaryResponse
import metisloop.services.persona.api.generateWeightsResponse
import metisloop.services.persona.api.getPersonaPromptResponse
import metisloop.services.persona.api.getPersonaResponse
import metisloop.services.persona.api.listPersonasResponse
import metisloop.services.persona.api.updatePersonaResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.shared.lib.service.ServiceRouter

class PersonaService(val router: ServiceRouter) :
    PersonaServiceGrpcKt.PersonaServiceCoroutineImplBase() {

    override suspend fun createPersona(request: CreatePersonaRequest): CreatePersonaResponse =
        router.authRequest(
            PersonaConst.VerticleAddress.CREATE_PERSONA_ADDRESS,
            request,
            onError = { errorStatus -> createPersonaResponse { this.status = errorStatus } },
        )

    override suspend fun updatePersona(request: UpdatePersonaRequest): UpdatePersonaResponse =
        router.authRequest(
            PersonaConst.VerticleAddress.UPDATE_PERSONA_ADDRESS,
            request,
            onError = { errorStatus -> updatePersonaResponse { this.status = errorStatus } },
        )

    override suspend fun getPersona(request: GetPersonaRequest): GetPersonaResponse =
        router.authRequest(
            PersonaConst.VerticleAddress.GET_PERSONA_ADDRESS,
            request,
            onError = { errorStatus -> getPersonaResponse { this.status = errorStatus } },
        )

    override suspend fun listPersonas(request: ListPersonasRequest): ListPersonasResponse =
        router.authRequest(
            PersonaConst.VerticleAddress.LIST_PERSONAS_ADDRESS,
            request,
            onError = { errorStatus -> listPersonasResponse { this.status = errorStatus } },
        )

    override suspend fun generateAttributes(
        request: GenerateAttributesRequest
    ): GenerateAttributesResponse =
        router.authRequest(
            PersonaConst.VerticleAddress.GENERATE_ATTRIBUTES_ADDRESS,
            request,
            onError = { errorStatus -> generateAttributesResponse { this.status = errorStatus } },
        )

    override suspend fun generateWeights(request: GenerateWeightsRequest): GenerateWeightsResponse =
        router.authRequest(
            PersonaConst.VerticleAddress.GENERATE_WEIGHTS_ADDRESS,
            request,
            onError = { errorStatus -> generateWeightsResponse { this.status = errorStatus } },
        )

    override suspend fun generateSummary(request: GenerateSummaryRequest): GenerateSummaryResponse =
        router.authRequest(
            PersonaConst.VerticleAddress.GENERATE_SUMMARY_ADDRESS,
            request,
            onError = { errorStatus -> generateSummaryResponse { this.status = errorStatus } },
        )

    override suspend fun getPersonaPrompt(
        request: GetPersonaPromptRequest
    ): GetPersonaPromptResponse =
        router.authRequest(
            PersonaConst.VerticleAddress.GET_PERSONA_PROMPT_ADDRESS,
            request,
            onError = { errorStatus -> getPersonaPromptResponse { this.status = errorStatus } },
        )
}
