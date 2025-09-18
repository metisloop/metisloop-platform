package metisloop.gateways.metis.app.api.account

import io.grpc.Context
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
import metisloop.gateways.metis.app.MetisConst.AccountAddress
import metisloop.shared.lib.patterns.serviceSendAndReceive

class AccountGateway(
    private val eventBus: EventBus,
    private val userContextKey: Context.Key<String>,
) : AccountGatewayGrpcKt.AccountGatewayCoroutineImplBase() {

    override suspend fun loginUser(request: LoginUserRequest): LoginUserResponse =
        serviceSendAndReceive(
            eventBus,
            AccountAddress.LOGIN_USER_ADDRESS,
            request,
            onError = { errorStatus -> loginUserResponse { this.status = errorStatus } },
        )

    override suspend fun getUser(request: GetUserRequest): GetUserResponse =
        serviceSendAndReceive(
            eventBus,
            AccountAddress.GET_USER_ADDRESS,
            request,
            onError = { errorStatus -> getUserResponse { this.status = errorStatus } },
        )

    override suspend fun updateUser(request: UpdateUserRequest): UpdateUserResponse =
        serviceSendAndReceive(
            eventBus,
            AccountAddress.UPDATE_USER_ADDRESS,
            request,
            onError = { errorStatus -> updateUserResponse { this.status = errorStatus } },
        )

    override suspend fun getOrganization(request: GetOrganizationRequest): GetOrganizationResponse {
        return serviceSendAndReceive(
            eventBus = eventBus,
            address = AccountAddress.GET_ORGANIZATION_ADDRESS,
            request = request,
            onError = { errorStatus -> getOrganizationResponse { this.status = errorStatus } },
            userContextKey = userContextKey,
        )
    }

    override suspend fun updateOrganization(
        request: UpdateOrganizationRequest
    ): UpdateOrganizationResponse =
        serviceSendAndReceive(
            eventBus,
            AccountAddress.UPDATE_ORGANIZATION_ADDRESS,
            request,
            onError = { errorStatus -> updateOrganizationResponse { this.status = errorStatus } },
        )

    override suspend fun listOrganizationUsers(
        request: ListOrganizationUsersRequest
    ): ListOrganizationUsersResponse =
        serviceSendAndReceive(
            eventBus,
            AccountAddress.LIST_ORGANIZATION_USERS_ADDRESS,
            request,
            onError = { errorStatus -> listOrganizationUsersResponse { this.status = errorStatus } },
        )
}
