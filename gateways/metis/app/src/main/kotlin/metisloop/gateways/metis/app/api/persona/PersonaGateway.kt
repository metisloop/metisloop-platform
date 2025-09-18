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
import metisloop.shared.lib.patterns.serviceSendAndReceive

class PersonaGateway(val eventBus: EventBus) :
    PersonaGatewayGrpcKt.PersonaGatewayCoroutineImplBase() {

    private val createPersonaAddress = MetisConst.PersonaAddress.CREATE_PERSONA_ADDRESS
    private val deletePersonaAddress = MetisConst.PersonaAddress.DELETE_PERSONA_ADDRESS
    private val getPersonaAddress = MetisConst.PersonaAddress.GET_PERSONA_ADDRESS
    private val listPersonasAddress = MetisConst.PersonaAddress.LIST_PERSONAS_ADDRESS

    override suspend fun createPersona(request: CreatePersonaRequest): CreatePersonaResponse =
        serviceSendAndReceive(
            eventBus,
            createPersonaAddress,
            request,
            onError = { errorStatus -> createPersonaResponse { this.status = errorStatus } },
        )

    override suspend fun deletePersona(request: DeletePersonaRequest): DeletePersonaResponse =
        serviceSendAndReceive(
            eventBus,
            deletePersonaAddress,
            request,
            onError = { errorStatus -> deletePersonaResponse { this.status = errorStatus } },
        )

    override suspend fun getPersona(request: GetPersonaRequest): GetPersonaResponse =
        serviceSendAndReceive(
            eventBus,
            getPersonaAddress,
            request,
            onError = { errorStatus -> getPersonaResponse { this.status = errorStatus } },
        )

    override suspend fun listPersonas(request: ListPersonasRequest): ListPersonasResponse =
        serviceSendAndReceive(
            eventBus,
            listPersonasAddress,
            request,
            onError = { errorStatus -> listPersonasResponse { this.status = errorStatus } },
        )
}
