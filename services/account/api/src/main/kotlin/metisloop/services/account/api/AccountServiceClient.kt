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

    fun getUser(request: GetUserRequest): GetUserResponse = accountService.getUser(request)

    fun updateUser(request: UpdateUserRequest): UpdateUserResponse =
        accountService.updateUser(request)

    fun getOrganization(request: GetOrganizationRequest): GetOrganizationResponse =
        accountService.getOrganization(request)

    fun updateOrganization(request: UpdateOrganizationRequest): UpdateOrganizationResponse =
        accountService.updateOrganization(request)

    fun listOrganizationUsers(
        busHeaders: MultiMap,
        request: ListOrganizationUsersRequest,
    ): ListOrganizationUsersResponse =
        withHeaders(accountService, busHeaders).listOrganizationUsers(request)
}
