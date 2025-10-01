package metisloop.gateways.metis.app.api.account

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.account.ListOrganizationUsersRequest
import metisloop.gateways.metis.api.account.listOrganizationUsersResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.account.api.listOrganizationUsersRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ListOrganizationUsersGateway(context: MetisContext) : BaseVerticle() {

    private val accountClient = context.accountServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.AccountAddress.LIST_ORGANIZATION_USERS_ADDRESS)
    }

    @MessageHandler
    suspend fun onListOrganizationUsersRequest(message: Message<ListOrganizationUsersRequest>) {
        val request = message.body()
        logInfo("Received request to list organization users: $request")

        val response =
            accountClient.listOrganizationUsers(
                message.headers(),
                listOrganizationUsersRequest { this.organizationId = request.organizationId },
            )

        message.reply(
            listOrganizationUsersResponse {
                this.status = response.status
                this.users.addAll(response.usersList.map { asGatewayUser(it) })
            }
        )
    }
}
