package metisloop.services.account.app.api

import io.vertx.core.eventbus.EventBus
import metisloop.services.account.api.AccountGatewayGrpcKt
import metisloop.services.account.api.GetOrganizationRequest
import metisloop.services.account.api.GetOrganizationResponse
import metisloop.services.account.api.GetUserRequest
import metisloop.services.account.api.GetUserResponse
import metisloop.services.account.api.ListOrganizationUsersRequest
import metisloop.services.account.api.ListOrganizationUsersResponse
import metisloop.services.account.api.LoginUserRequest
import metisloop.services.account.api.LoginUserResponse
import metisloop.services.account.api.UpdateOrganizationRequest
import metisloop.services.account.api.UpdateOrganizationResponse
import metisloop.services.account.api.UpdateUserRequest
import metisloop.services.account.api.UpdateUserResponse
import metisloop.services.account.api.getOrganizationResponse
import metisloop.services.account.api.getUserResponse
import metisloop.services.account.api.listOrganizationUsersResponse
import metisloop.services.account.api.loginUserResponse
import metisloop.services.account.api.updateOrganizationResponse
import metisloop.services.account.api.updateUserResponse
import metisloop.services.account.app.AccountConst
import metisloop.shared.lib.patterns.serviceSendAndReceive

class AccountService(val eventBus: EventBus) :
    AccountGatewayGrpcKt.AccountGatewayCoroutineImplBase() {

    override suspend fun loginUser(request: LoginUserRequest): LoginUserResponse =
        serviceSendAndReceive(
            eventBus,
            AccountConst.VerticleAddress.LOGIN_USER_ADDRESS,
            request,
            onError = { errorStatus -> loginUserResponse { this.status = errorStatus } },
        )

    override suspend fun getUser(request: GetUserRequest): GetUserResponse =
        serviceSendAndReceive(
            eventBus,
            AccountConst.VerticleAddress.GET_USER_ADDRESS,
            request,
            onError = { errorStatus -> getUserResponse { this.status = errorStatus } },
        )

    override suspend fun updateUser(request: UpdateUserRequest): UpdateUserResponse =
        serviceSendAndReceive(
            eventBus,
            AccountConst.VerticleAddress.UPDATE_USER_ADDRESS,
            request,
            onError = { errorStatus -> updateUserResponse { this.status = errorStatus } },
        )

    override suspend fun getOrganization(request: GetOrganizationRequest): GetOrganizationResponse =
        serviceSendAndReceive(
            eventBus,
            AccountConst.VerticleAddress.GET_ORGANIZATION_ADDRESS,
            request,
            onError = { errorStatus -> getOrganizationResponse { this.status = errorStatus } },
        )

    override suspend fun updateOrganization(
        request: UpdateOrganizationRequest
    ): UpdateOrganizationResponse =
        serviceSendAndReceive(
            eventBus,
            AccountConst.VerticleAddress.UPDATE_ORGANIZATION_ADDRESS,
            request,
            onError = { errorStatus -> updateOrganizationResponse { this.status = errorStatus } },
        )

    override suspend fun listOrganizationUsers(
        request: ListOrganizationUsersRequest
    ): ListOrganizationUsersResponse =
        serviceSendAndReceive(
            eventBus,
            AccountConst.VerticleAddress.LIST_ORGANIZATION_USERS_ADDRESS,
            request,
            onError = { errorStatus -> listOrganizationUsersResponse { this.status = errorStatus } },
        )
}
