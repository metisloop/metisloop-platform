package metisloop.gateways.metis.app.api.persona

import io.vertx.core.eventbus.EventBus
import metisloop.gateways.metis.api.CreatePersonaRequest
import metisloop.gateways.metis.api.CreatePersonaResponse
import metisloop.gateways.metis.api.DeletePersonaRequest
import metisloop.gateways.metis.api.DeletePersonaResponse
import metisloop.gateways.metis.api.GetPersonaRequest
import metisloop.gateways.metis.api.GetPersonaResponse
import metisloop.gateways.metis.api.ListPersonasRequest
import metisloop.gateways.metis.api.ListPersonasResponse
import metisloop.gateways.metis.api.PersonaGatewayGrpcKt
import metisloop.gateways.metis.api.createPersonaResponse
import metisloop.gateways.metis.api.deletePersonaResponse
import metisloop.gateways.metis.api.getPersonaResponse
import metisloop.gateways.metis.api.listPersonasResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.shared.lib.patterns.sendAndReceiveSafely
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.status.StatusErrors.INTERNAL_ERROR_STATUS_ERROR

class PersonaGateway(val eventBus: EventBus) :
    PersonaGatewayGrpcKt.PersonaGatewayCoroutineImplBase() {

    private val createPersonaAddress = MetisConst.PersonaAddress.CREATE_PERSONA_ADDRESS
    private val deletePersonaAddress = MetisConst.PersonaAddress.DELETE_PERSONA_ADDRESS
    private val getPersonaAddress = MetisConst.PersonaAddress.GET_PERSONA_ADDRESS
    private val listPersonasAddress = MetisConst.PersonaAddress.LIST_PERSONAS_ADDRESS

    override suspend fun createPersona(request: CreatePersonaRequest): CreatePersonaResponse =
        sendAndReceiveSafely(
            eventBus,
            createPersonaAddress,
            request,
            onError = { error ->
                createPersonaResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun deletePersona(request: DeletePersonaRequest): DeletePersonaResponse =
        sendAndReceiveSafely(
            eventBus,
            deletePersonaAddress,
            request,
            onError = { error ->
                deletePersonaResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun getPersona(request: GetPersonaRequest): GetPersonaResponse =
        sendAndReceiveSafely(
            eventBus,
            getPersonaAddress,
            request,
            onError = { error ->
                getPersonaResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun listPersonas(request: ListPersonasRequest): ListPersonasResponse =
        sendAndReceiveSafely(
            eventBus,
            listPersonasAddress,
            request,
            onError = { error ->
                listPersonasResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )
}
