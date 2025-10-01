package metisloop.gateways.metis.api

import io.grpc.stub.MetadataUtils.newAttachHeadersInterceptor
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.shared.lib.SharedConst.AuthHeader
import metisloop.shared.lib.app.AppClient

class MetisGatewayClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject = config.getJsonObject("gateways").getJsonObject("metis")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private var basePersonaGateway: PersonaGatewayGrpc.PersonaGatewayBlockingStub =
        PersonaGatewayGrpc.newBlockingStub(channel)

    private var baseScenarioGateway: ScenarioGatewayGrpc.ScenarioGatewayBlockingStub =
        ScenarioGatewayGrpc.newBlockingStub(channel)

    private var baseAccountGateway: AccountGatewayGrpc.AccountGatewayBlockingStub =
        AccountGatewayGrpc.newBlockingStub(channel)

    private var baseInterviewGateway: InterviewGatewayGrpc.InterviewGatewayBlockingStub =
        InterviewGatewayGrpc.newBlockingStub(channel)

    fun withUserId(userId: String): MetisGatewayClient {
        this.basePersonaGateway =
            basePersonaGateway.withInterceptors(
                newAttachHeadersInterceptor(createMetadata(AuthHeader.GATEWAY_USER_HEADER, userId))
            )
        this.baseScenarioGateway =
            baseScenarioGateway.withInterceptors(
                newAttachHeadersInterceptor(createMetadata(AuthHeader.GATEWAY_USER_HEADER, userId))
            )
        this.baseAccountGateway =
            baseAccountGateway.withInterceptors(
                newAttachHeadersInterceptor(createMetadata(AuthHeader.GATEWAY_USER_HEADER, userId))
            )
        this.baseInterviewGateway =
            baseInterviewGateway.withInterceptors(
                newAttachHeadersInterceptor(createMetadata(AuthHeader.GATEWAY_USER_HEADER, userId))
            )
        return this
    }

    fun createPersona(request: CreatePersonaRequest): CreatePersonaResponse =
        basePersonaGateway.createPersona(request)

    fun getPersona(request: GetPersonaRequest): GetPersonaResponse =
        basePersonaGateway.getPersona(request)

    fun updatePersona(request: UpdatePersonaRequest): UpdatePersonaResponse =
        basePersonaGateway.updatePersona(request)

    fun listPersonas(request: ListPersonasRequest): ListPersonasResponse =
        basePersonaGateway.listPersonas(request)

    fun generateAttributes(request: GenerateAttributesRequest): GenerateAttributesResponse =
        basePersonaGateway.generateAttributes(request)

    fun generateWeights(request: GenerateWeightsRequest): GenerateWeightsResponse =
        basePersonaGateway.generateWeights(request)

    fun createScenario(request: CreateScenarioRequest): CreateScenarioResponse =
        baseScenarioGateway.createScenario(request)

    fun listScenarios(request: ListScenariosRequest): ListScenariosResponse =
        baseScenarioGateway.listScenarios(request)

    fun getScenario(request: GetScenarioRequest): GetScenarioResponse =
        baseScenarioGateway.getScenario(request)

    fun runScenario(request: RunScenarioRequest): RunScenarioResponse =
        baseScenarioGateway.runScenario(request)

    fun listScenarioRuns(request: ListScenarioRunsRequest): ListScenarioRunsResponse =
        baseScenarioGateway.listScenarioRuns(request)

    fun getScenarioRun(request: GetScenarioRunRequest): GetScenarioRunResponse =
        baseScenarioGateway.getScenarioRun(request)

    fun streamScenarioRun(request: StreamScenarioRunRequest): Iterator<ScenarioRunEvent> =
        baseScenarioGateway.streamScenarioRun(request)

    fun previewObjectives(request: PreviewObjectivesRequest): PreviewObjectivesResponse =
        baseScenarioGateway.previewObjectives(request)

    fun loginUser(request: LoginUserRequest): LoginUserResponse =
        baseAccountGateway.loginUser(request)

    fun getUser(request: GetUserRequest): GetUserResponse = baseAccountGateway.getUser(request)

    fun updateUser(request: UpdateUserRequest): UpdateUserResponse =
        baseAccountGateway.updateUser(request)

    fun getOrganization(request: GetOrganizationRequest): GetOrganizationResponse =
        baseAccountGateway.getOrganization(request)

    fun updateOrganization(request: UpdateOrganizationRequest): UpdateOrganizationResponse =
        baseAccountGateway.updateOrganization(request)

    fun listOrganizationUsers(
        request: ListOrganizationUsersRequest
    ): ListOrganizationUsersResponse = baseAccountGateway.listOrganizationUsers(request)

    fun createSession(request: CreateSessionRequest): CreateSessionResponse =
        baseInterviewGateway.createSession(request)

    fun getSession(request: GetSessionRequest): GetSessionResponse =
        baseInterviewGateway.getSession(request)

    fun addPersona(request: AddPersonaRequest): AddPersonaResponse =
        baseInterviewGateway.addPersona(request)

    fun removePersona(request: RemovePersonaRequest): RemovePersonaResponse =
        baseInterviewGateway.removePersona(request)

    fun streamSession(request: StreamSessionRequest): Iterator<SessionEvent> =
        baseInterviewGateway.streamSession(request)

    fun sendMessage(request: SendMessageRequest): SendMessageResponse =
        baseInterviewGateway.sendMessage(request)
}
