package metisloop.gateways.metis.app.api.persona

import io.vertx.core.eventbus.EventBus
import metisloop.gateways.metis.MetisConst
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
import metisloop.shared.lib.verticle.sendAndReceiveSafely
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.status.StatusErrors.INTERNAL_ERROR_STATUS_ERROR

class PersonaGateway(val eventBus: EventBus) :
    PersonaGatewayGrpcKt.PersonaGatewayCoroutineImplBase() {

    private val writePersonaAddress = MetisConst.VerticleAddress.WRITE_PERSONA_ADDRESS
    private val readPersonaAddress = MetisConst.VerticleAddress.READ_PERSONA_ADDRESS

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
