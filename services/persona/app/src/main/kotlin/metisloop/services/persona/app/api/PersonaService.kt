package metisloop.services.persona.app.api

import io.vertx.core.eventbus.EventBus
import metisloop.services.persona.PersonaConst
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
import metisloop.shared.lib.patterns.sendAndReceiveSafely
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.status.StatusErrors.INTERNAL_ERROR_STATUS_ERROR

class PersonaService(val eventBus: EventBus) :
    PersonaServiceGrpcKt.PersonaServiceCoroutineImplBase() {

    private val writePersonaAddress = PersonaConst.VerticleAddress.WRITE_PERSONA_ADDRESS
    private val readPersonaAddress = PersonaConst.VerticleAddress.READ_PERSONA_ADDRESS

    override suspend fun createPersona(request: CreatePersonaRequest): CreatePersonaResponse =
        sendAndReceiveSafely(
            eventBus,
            writePersonaAddress,
            request,
            onError = { error ->
                createPersonaResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun deletePersona(request: DeletePersonaRequest): DeletePersonaResponse =
        sendAndReceiveSafely(
            eventBus,
            writePersonaAddress,
            request,
            onError = { error ->
                deletePersonaResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun getPersona(request: GetPersonaRequest): GetPersonaResponse =
        sendAndReceiveSafely(
            eventBus,
            readPersonaAddress,
            request,
            onError = { error ->
                getPersonaResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun listPersonas(request: ListPersonasRequest): ListPersonasResponse =
        sendAndReceiveSafely(
            eventBus,
            readPersonaAddress,
            request,
            onError = { error ->
                listPersonasResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )
}
