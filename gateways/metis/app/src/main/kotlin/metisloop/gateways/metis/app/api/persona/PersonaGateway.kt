package metisloop.gateways.metis.app.api.persona

import metisloop.gateways.metis.api.persona.CreatePersonaRequest
import metisloop.gateways.metis.api.persona.CreatePersonaResponse
import metisloop.gateways.metis.api.persona.GenerateAttributesRequest
import metisloop.gateways.metis.api.persona.GenerateAttributesResponse
import metisloop.gateways.metis.api.persona.GenerateSummaryRequest
import metisloop.gateways.metis.api.persona.GenerateSummaryResponse
import metisloop.gateways.metis.api.persona.GenerateWeightsRequest
import metisloop.gateways.metis.api.persona.GenerateWeightsResponse
import metisloop.gateways.metis.api.persona.GetPersonaRequest
import metisloop.gateways.metis.api.persona.GetPersonaResponse
import metisloop.gateways.metis.api.persona.ListPersonasRequest
import metisloop.gateways.metis.api.persona.ListPersonasResponse
import metisloop.gateways.metis.api.persona.PersonaGatewayGrpcKt
import metisloop.gateways.metis.api.persona.UpdatePersonaRequest
import metisloop.gateways.metis.api.persona.UpdatePersonaResponse
import metisloop.gateways.metis.api.persona.createPersonaResponse
import metisloop.gateways.metis.api.persona.generateAttributesResponse
import metisloop.gateways.metis.api.persona.generateSummaryResponse
import metisloop.gateways.metis.api.persona.generateWeightsResponse
import metisloop.gateways.metis.api.persona.getPersonaResponse
import metisloop.gateways.metis.api.persona.listPersonasResponse
import metisloop.gateways.metis.api.persona.updatePersonaResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.shared.lib.service.ServiceRouter

class PersonaGateway(private val router: ServiceRouter) :
    PersonaGatewayGrpcKt.PersonaGatewayCoroutineImplBase() {

    private val createPersonaAddress = MetisConst.PersonaAddress.CREATE_PERSONA_ADDRESS
    private val updatePersonaAddress = MetisConst.PersonaAddress.UPDATE_PERSONA_ADDRESS
    private val getPersonaAddress = MetisConst.PersonaAddress.GET_PERSONA_ADDRESS
    private val listPersonasAddress = MetisConst.PersonaAddress.LIST_PERSONAS_ADDRESS
    private val generateAttributesAddress = MetisConst.PersonaAddress.GENERATE_ATTRIBUTES_ADDRESS
    private val generateWeightsAddress = MetisConst.PersonaAddress.GENERATE_WEIGHTS_ADDRESS
    private val generateSummaryAddress = MetisConst.PersonaAddress.GENERATE_SUMMARY_ADDRESS

    override suspend fun createPersona(request: CreatePersonaRequest): CreatePersonaResponse =
        router.authRequest(
            createPersonaAddress,
            request,
            onError = { errorStatus -> createPersonaResponse { this.status = errorStatus } },
        )

    override suspend fun updatePersona(request: UpdatePersonaRequest): UpdatePersonaResponse =
        router.authRequest(
            updatePersonaAddress,
            request,
            onError = { errorStatus -> updatePersonaResponse { this.status = errorStatus } },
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

    override suspend fun generateAttributes(
        request: GenerateAttributesRequest
    ): GenerateAttributesResponse =
        router.authRequest(
            generateAttributesAddress,
            request,
            onError = { errorStatus -> generateAttributesResponse { this.status = errorStatus } },
        )

    override suspend fun generateWeights(request: GenerateWeightsRequest): GenerateWeightsResponse =
        router.authRequest(
            generateWeightsAddress,
            request,
            onError = { errorStatus -> generateWeightsResponse { this.status = errorStatus } },
        )

    override suspend fun generateSummary(request: GenerateSummaryRequest): GenerateSummaryResponse =
        router.authRequest(
            generateSummaryAddress,
            request,
            onError = { errorStatus -> generateSummaryResponse { this.status = errorStatus } },
        )
}
