package metisloop.services.persona.app.api

import metisloop.services.persona.api.CreatePersonaRequest
import metisloop.services.persona.api.CreatePersonaResponse
import metisloop.services.persona.api.DeletePersonaRequest
import metisloop.services.persona.api.DeletePersonaResponse
import metisloop.services.persona.api.GetPersonaRequest
import metisloop.services.persona.api.GetPersonaResponse
import metisloop.services.persona.api.ListPersonasRequest
import metisloop.services.persona.api.ListPersonasResponse
import metisloop.services.persona.api.PersonaServiceGrpcKt
import metisloop.services.persona.api.PreviewPersonaRequest
import metisloop.services.persona.api.PreviewPersonaResponse
import metisloop.services.persona.api.createPersonaResponse
import metisloop.services.persona.api.deletePersonaResponse
import metisloop.services.persona.api.getPersonaResponse
import metisloop.services.persona.api.listPersonasResponse
import metisloop.services.persona.api.previewPersonaResponse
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

    override suspend fun deletePersona(request: DeletePersonaRequest): DeletePersonaResponse =
        router.authRequest(
            PersonaConst.VerticleAddress.DELETE_PERSONA_ADDRESS,
            request,
            onError = { errorStatus -> deletePersonaResponse { this.status = errorStatus } },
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

    override suspend fun previewPersona(request: PreviewPersonaRequest): PreviewPersonaResponse =
        router.authRequest(
            PersonaConst.VerticleAddress.PREVIEW_PERSONA_ADDRESS,
            request,
            onError = { errorStatus -> previewPersonaResponse { this.status = errorStatus } },
        )
}
