package metisloop.services.persona.app.api

import io.vertx.core.eventbus.EventBus
import metisloop.services.persona.api.CreatePersonaRequest
import metisloop.services.persona.api.CreatePersonaResponse
import metisloop.services.persona.api.DeletePersonaRequest
import metisloop.services.persona.api.DeletePersonaResponse
import metisloop.services.persona.api.GetPersonaRequest
import metisloop.services.persona.api.GetPersonaResponse
import metisloop.services.persona.api.ListPersonasRequest
import metisloop.services.persona.api.ListPersonasResponse
import metisloop.services.persona.api.PersonaServiceGrpcKt
import metisloop.services.persona.api.createPersonaResponse
import metisloop.services.persona.api.deletePersonaResponse
import metisloop.services.persona.api.getPersonaResponse
import metisloop.services.persona.api.listPersonasResponse
import metisloop.services.persona.app.PersonaConst
import metisloop.shared.lib.patterns.sendAndReceive

class PersonaService(val eventBus: EventBus) :
    PersonaServiceGrpcKt.PersonaServiceCoroutineImplBase() {

    override suspend fun createPersona(request: CreatePersonaRequest): CreatePersonaResponse =
        sendAndReceive(
            eventBus,
            PersonaConst.VerticleAddress.CREATE_PERSONA_ADDRESS,
            request,
            onError = { errorStatus -> createPersonaResponse { this.status = errorStatus } },
        )

    override suspend fun deletePersona(request: DeletePersonaRequest): DeletePersonaResponse =
        sendAndReceive(
            eventBus,
            PersonaConst.VerticleAddress.DELETE_PERSONA_ADDRESS,
            request,
            onError = { errorStatus -> deletePersonaResponse { this.status = errorStatus } },
        )

    override suspend fun getPersona(request: GetPersonaRequest): GetPersonaResponse =
        sendAndReceive(
            eventBus,
            PersonaConst.VerticleAddress.GET_PERSONA_ADDRESS,
            request,
            onError = { errorStatus -> getPersonaResponse { this.status = errorStatus } },
        )

    override suspend fun listPersonas(request: ListPersonasRequest): ListPersonasResponse =
        sendAndReceive(
            eventBus,
            PersonaConst.VerticleAddress.LIST_PERSONAS_ADDRESS,
            request,
            onError = { errorStatus -> listPersonasResponse { this.status = errorStatus } },
        )
}
