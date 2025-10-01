package metisloop.gateways.metis.app.api.account

import metisloop.gateways.metis.api.account.AccountGatewayGrpcKt
import metisloop.gateways.metis.api.account.GetOrganizationRequest
import metisloop.gateways.metis.api.account.GetOrganizationResponse
import metisloop.gateways.metis.api.account.GetUserRequest
import metisloop.gateways.metis.api.account.GetUserResponse
import metisloop.gateways.metis.api.account.ListOrganizationUsersRequest
import metisloop.gateways.metis.api.account.ListOrganizationUsersResponse
import metisloop.gateways.metis.api.account.LoginUserRequest
import metisloop.gateways.metis.api.account.LoginUserResponse
import metisloop.gateways.metis.api.account.UpdateOrganizationRequest
import metisloop.gateways.metis.api.account.UpdateOrganizationResponse
import metisloop.gateways.metis.api.account.UpdateUserRequest
import metisloop.gateways.metis.api.account.UpdateUserResponse
import metisloop.gateways.metis.api.account.getOrganizationResponse
import metisloop.gateways.metis.api.account.getUserResponse
import metisloop.gateways.metis.api.account.listOrganizationUsersResponse
import metisloop.gateways.metis.api.account.loginUserResponse
import metisloop.gateways.metis.api.account.updateOrganizationResponse
import metisloop.gateways.metis.api.account.updateUserResponse
import metisloop.gateways.metis.app.MetisConst.AccountAddress
import metisloop.shared.lib.service.ServiceRouter

class AccountGateway(private val router: ServiceRouter) :
    AccountGatewayGrpcKt.AccountGatewayCoroutineImplBase() {

    override suspend fun loginUser(request: LoginUserRequest): LoginUserResponse =
        router.request(
            address = AccountAddress.LOGIN_USER_ADDRESS,
            request = request,
            onError = { errorStatus -> loginUserResponse { this.status = errorStatus } },
        )

    override suspend fun getUser(request: GetUserRequest): GetUserResponse =
        router.authRequest(
            address = AccountAddress.GET_USER_ADDRESS,
            request = request,
            onError = { errorStatus -> getUserResponse { this.status = errorStatus } },
        )

    override suspend fun updateUser(request: UpdateUserRequest): UpdateUserResponse =
        router.authRequest(
            AccountAddress.UPDATE_USER_ADDRESS,
            request,
            onError = { errorStatus -> updateUserResponse { this.status = errorStatus } },
        )

    override suspend fun getOrganization(request: GetOrganizationRequest): GetOrganizationResponse =
        router.authRequest(
            address = AccountAddress.GET_ORGANIZATION_ADDRESS,
            request = request,
            onError = { errorStatus -> getOrganizationResponse { this.status = errorStatus } },
        )

    override suspend fun updateOrganization(
        request: UpdateOrganizationRequest
    ): UpdateOrganizationResponse =
        router.authRequest(
            address = AccountAddress.UPDATE_ORGANIZATION_ADDRESS,
            request = request,
            onError = { errorStatus -> updateOrganizationResponse { this.status = errorStatus } },
        )

    override suspend fun listOrganizationUsers(
        request: ListOrganizationUsersRequest
    ): ListOrganizationUsersResponse =
        router.authRequest(
            address = AccountAddress.LIST_ORGANIZATION_USERS_ADDRESS,
            request = request,
            onError = { errorStatus -> listOrganizationUsersResponse { this.status = errorStatus } },
        )
}
