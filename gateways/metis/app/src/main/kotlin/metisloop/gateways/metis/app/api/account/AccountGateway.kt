package metisloop.gateways.metis.app.api.account

import metisloop.gateways.metis.api.AccountGatewayGrpcKt
import metisloop.gateways.metis.api.GetOrganizationRequest
import metisloop.gateways.metis.api.GetOrganizationResponse
import metisloop.gateways.metis.api.GetUserRequest
import metisloop.gateways.metis.api.GetUserResponse
import metisloop.gateways.metis.api.ListOrganizationUsersRequest
import metisloop.gateways.metis.api.ListOrganizationUsersResponse
import metisloop.gateways.metis.api.LoginUserRequest
import metisloop.gateways.metis.api.LoginUserResponse
import metisloop.gateways.metis.api.UpdateOrganizationRequest
import metisloop.gateways.metis.api.UpdateOrganizationResponse
import metisloop.gateways.metis.api.UpdateUserRequest
import metisloop.gateways.metis.api.UpdateUserResponse
import metisloop.gateways.metis.api.getOrganizationResponse
import metisloop.gateways.metis.api.getUserResponse
import metisloop.gateways.metis.api.listOrganizationUsersResponse
import metisloop.gateways.metis.api.loginUserResponse
import metisloop.gateways.metis.api.updateOrganizationResponse
import metisloop.gateways.metis.api.updateUserResponse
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
