package metisloop.gateways.metis.api

import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.shared.lib.app.AppClient

class MetisGatewayClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject = config.getJsonObject("gateways").getJsonObject("metis")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private val personaGateway: PersonaGatewayGrpc.PersonaGatewayBlockingStub =
        PersonaGatewayGrpc.newBlockingStub(channel)

    private val scenarioGateway: ScenarioGatewayGrpc.ScenarioGatewayBlockingStub =
        ScenarioGatewayGrpc.newBlockingStub(channel)

    private val accountGateway: AccountGatewayGrpc.AccountGatewayBlockingStub =
        AccountGatewayGrpc.newBlockingStub(channel)

    fun createPersona(request: CreatePersonaRequest): CreatePersonaResponse =
        personaGateway.createPersona(request)

    fun getPersona(request: GetPersonaRequest): GetPersonaResponse =
        personaGateway.getPersona(request)

    fun deletePersona(request: DeletePersonaRequest): DeletePersonaResponse =
        personaGateway.deletePersona(request)

    fun listPersonas(request: ListPersonasRequest): ListPersonasResponse =
        personaGateway.listPersonas(request)

    fun createScenario(request: CreateScenarioRequest): CreateScenarioResponse =
        scenarioGateway.createScenario(request)

    fun listScenarios(request: ListScenariosRequest): ListScenariosResponse =
        scenarioGateway.listScenarios(request)

    fun runScenario(request: RunScenarioRequest): RunScenarioResponse =
        scenarioGateway.runScenario(request)

    fun listScenarioRuns(request: ListScenarioRunsRequest): ListScenarioRunsResponse =
        scenarioGateway.listScenarioRuns(request)

    fun streamScenarioRun(request: StreamScenarioRunRequest): Iterator<ScenarioRunEvent> =
        scenarioGateway.streamScenarioRun(request)

    fun loginUser(request: LoginUserRequest): LoginUserResponse = accountGateway.loginUser(request)

    fun getUser(request: GetUserRequest): GetUserResponse = accountGateway.getUser(request)

    fun updateUser(request: UpdateUserRequest): UpdateUserResponse =
        accountGateway.updateUser(request)

    fun getOrganization(request: GetOrganizationRequest): GetOrganizationResponse =
        accountGateway.getOrganization(request)

    fun updateOrganization(request: UpdateOrganizationRequest): UpdateOrganizationResponse =
        accountGateway.updateOrganization(request)

    fun listOrganizationUsers(
        request: ListOrganizationUsersRequest
    ): ListOrganizationUsersResponse = accountGateway.listOrganizationUsers(request)
}
