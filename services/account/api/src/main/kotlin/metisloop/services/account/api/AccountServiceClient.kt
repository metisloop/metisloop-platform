package metisloop.services.account.api

import io.vertx.core.MultiMap
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.shared.lib.app.AppClient

class AccountServiceClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject =
        config.getJsonObject("services").getJsonObject("account")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private val accountService: AccountGatewayGrpc.AccountGatewayBlockingStub =
        AccountGatewayGrpc.newBlockingStub(channel)

    fun loginUser(request: LoginUserRequest): LoginUserResponse = accountService.loginUser(request)

    fun getUser(busHeaders: MultiMap, request: GetUserRequest): GetUserResponse =
        withHeaders(accountService, busHeaders).getUser(request)

    fun updateUser(busHeaders: MultiMap, request: UpdateUserRequest): UpdateUserResponse =
        withHeaders(accountService, busHeaders).updateUser(request)

    fun getOrganization(
        busHeaders: MultiMap,
        request: GetOrganizationRequest,
    ): GetOrganizationResponse = withHeaders(accountService, busHeaders).getOrganization(request)

    fun updateOrganization(
        busHeaders: MultiMap,
        request: UpdateOrganizationRequest,
    ): UpdateOrganizationResponse =
        withHeaders(accountService, busHeaders).updateOrganization(request)

    fun listOrganizationUsers(
        busHeaders: MultiMap,
        request: ListOrganizationUsersRequest,
    ): ListOrganizationUsersResponse =
        withHeaders(accountService, busHeaders).listOrganizationUsers(request)
}
