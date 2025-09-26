package metisloop.gateways.metis.app.api.persona

import metisloop.gateways.metis.api.CreatePersonaRequest
import metisloop.gateways.metis.api.CreatePersonaResponse
import metisloop.gateways.metis.api.DeletePersonaRequest
import metisloop.gateways.metis.api.DeletePersonaResponse
import metisloop.gateways.metis.api.GetPersonaRequest
import metisloop.gateways.metis.api.GetPersonaResponse
import metisloop.gateways.metis.api.ListPersonasRequest
import metisloop.gateways.metis.api.ListPersonasResponse
import metisloop.gateways.metis.api.PersonaGatewayGrpcKt
import metisloop.gateways.metis.api.PreviewPersonaRequest
import metisloop.gateways.metis.api.PreviewPersonaResponse
import metisloop.gateways.metis.api.createPersonaResponse
import metisloop.gateways.metis.api.deletePersonaResponse
import metisloop.gateways.metis.api.getPersonaResponse
import metisloop.gateways.metis.api.listPersonasResponse
import metisloop.gateways.metis.api.previewPersonaResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.shared.lib.service.ServiceRouter

class PersonaGateway(private val router: ServiceRouter) :
    PersonaGatewayGrpcKt.PersonaGatewayCoroutineImplBase() {

    private val createPersonaAddress = MetisConst.PersonaAddress.CREATE_PERSONA_ADDRESS
    private val deletePersonaAddress = MetisConst.PersonaAddress.DELETE_PERSONA_ADDRESS
    private val getPersonaAddress = MetisConst.PersonaAddress.GET_PERSONA_ADDRESS
    private val listPersonasAddress = MetisConst.PersonaAddress.LIST_PERSONAS_ADDRESS
    private val previewPersonaAddress = MetisConst.PersonaAddress.PREVIEW_PERSONA_ADDRESS

    override suspend fun createPersona(request: CreatePersonaRequest): CreatePersonaResponse =
        router.authRequest(
            createPersonaAddress,
            request,
            onError = { errorStatus -> createPersonaResponse { this.status = errorStatus } },
        )

    override suspend fun deletePersona(request: DeletePersonaRequest): DeletePersonaResponse =
        router.authRequest(
            deletePersonaAddress,
            request,
            onError = { errorStatus -> deletePersonaResponse { this.status = errorStatus } },
        )

    override suspend fun getPersona(request: GetPersonaRequest): GetPersonaResponse =
        router.authRequest(
            getPersonaAddress,
            request,
            onError = { errorStatus -> getPersonaResponse { this.status = errorStatus } },
        )

    override suspend fun listPersonas(request: ListPersonasRequest): ListPersonasResponse =
        router.authRequest(
            listPersonasAddress,
            request,
            onError = { errorStatus -> listPersonasResponse { this.status = errorStatus } },
        )

    override suspend fun previewPersona(request: PreviewPersonaRequest): PreviewPersonaResponse =
        router.authRequest(
            previewPersonaAddress,
            request,
            onError = { errorStatus -> previewPersonaResponse { this.status = errorStatus } },
        )
}
