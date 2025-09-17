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
import metisloop.shared.lib.StatusErrors.INTERNAL_ERROR_STATUS_ERROR
import metisloop.shared.lib.ext.failStatus
import metisloop.shared.lib.patterns.sendAndReceiveSafely

class AccountService(val eventBus: EventBus) :
    AccountGatewayGrpcKt.AccountGatewayCoroutineImplBase() {

    override suspend fun loginUser(request: LoginUserRequest): LoginUserResponse =
        sendAndReceiveSafely(
            eventBus,
            AccountConst.VerticleAddress.LOGIN_USER_ADDRESS,
            request,
            onError = { error ->
                loginUserResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun getUser(request: GetUserRequest): GetUserResponse =
        sendAndReceiveSafely(
            eventBus,
            AccountConst.VerticleAddress.GET_USER_ADDRESS,
            request,
            onError = { error ->
                getUserResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun updateUser(request: UpdateUserRequest): UpdateUserResponse =
        sendAndReceiveSafely(
            eventBus,
            AccountConst.VerticleAddress.UPDATE_USER_ADDRESS,
            request,
            onError = { error ->
                updateUserResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun getOrganization(request: GetOrganizationRequest): GetOrganizationResponse =
        sendAndReceiveSafely(
            eventBus,
            AccountConst.VerticleAddress.GET_ORGANIZATION_ADDRESS,
            request,
            onError = { error ->
                getOrganizationResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun updateOrganization(
        request: UpdateOrganizationRequest
    ): UpdateOrganizationResponse =
        sendAndReceiveSafely(
            eventBus,
            AccountConst.VerticleAddress.UPDATE_ORGANIZATION_ADDRESS,
            request,
            onError = { error ->
                updateOrganizationResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun listOrganizationUsers(
        request: ListOrganizationUsersRequest
    ): ListOrganizationUsersResponse =
        sendAndReceiveSafely(
            eventBus,
            AccountConst.VerticleAddress.LIST_ORGANIZATION_USERS_ADDRESS,
            request,
            onError = { error ->
                listOrganizationUsersResponse {
                    this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR)
                }
            },
        )
}
