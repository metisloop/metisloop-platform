package metisloop.gateways.metis.app.api.account

import io.vertx.core.eventbus.EventBus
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
import metisloop.gateways.metis.app.MetisConst
import metisloop.shared.lib.StatusErrors.INTERNAL_ERROR_STATUS_ERROR
import metisloop.shared.lib.ext.failStatus
import metisloop.shared.lib.patterns.sendAndReceiveSafely

class AccountGateway(val eventBus: EventBus) :
    AccountGatewayGrpcKt.AccountGatewayCoroutineImplBase() {

    private val loginUserAddress = MetisConst.AccountAddress.LOGIN_USER_ADDRESS
    private val getUserAddress = MetisConst.AccountAddress.GET_USER_ADDRESS
    private val updateUserAddress = MetisConst.AccountAddress.UPDATE_USER_ADDRESS
    private val getOrganizationAddress = MetisConst.AccountAddress.GET_ORGANIZATION_ADDRESS
    private val updateOrganizationAddress = MetisConst.AccountAddress.UPDATE_ORGANIZATION_ADDRESS
    private val listOrganizationUsersAddress =
        MetisConst.AccountAddress.LIST_ORGANIZATION_USERS_ADDRESS

    override suspend fun loginUser(request: LoginUserRequest): LoginUserResponse =
        sendAndReceiveSafely(
            eventBus,
            loginUserAddress,
            request,
            onError = { error ->
                loginUserResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun getUser(request: GetUserRequest): GetUserResponse =
        sendAndReceiveSafely(
            eventBus,
            getUserAddress,
            request,
            onError = { error ->
                getUserResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun updateUser(request: UpdateUserRequest): UpdateUserResponse =
        sendAndReceiveSafely(
            eventBus,
            updateUserAddress,
            request,
            onError = { error ->
                updateUserResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun getOrganization(request: GetOrganizationRequest): GetOrganizationResponse =
        sendAndReceiveSafely(
            eventBus,
            getOrganizationAddress,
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
            updateOrganizationAddress,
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
            listOrganizationUsersAddress,
            request,
            onError = { error ->
                listOrganizationUsersResponse {
                    this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR)
                }
            },
        )
}
