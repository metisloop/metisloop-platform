package metisloop.gateways.metis.app.api.account

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.account.UpdateUserRequest
import metisloop.gateways.metis.api.account.updateUserResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.account.api.updateUserRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class UpdateUserGateway(context: MetisContext) : BaseVerticle() {

    private val accountClient = context.accountServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.AccountAddress.UPDATE_USER_ADDRESS)
    }

    @MessageHandler
    suspend fun onUpdateUserRequest(message: Message<UpdateUserRequest>) {
        val request = message.body()
        logInfo("Received request to update user: $request")

        val response =
            accountClient.updateUser(
                message.headers(),
                updateUserRequest {
                    this.userId = request.userId
                    this.updates =
                        this.updates
                            .toBuilder()
                            .apply {
                                if (request.updates.hasRole()) {
                                    role = asServiceUserRole(request.updates.role)
                                }
                            }
                            .build()
                },
            )

        message.reply(
            updateUserResponse {
                this.status = response.status
                if (response.hasUser()) {
                    this.user = asGatewayUser(response.user)
                }
            }
        )
    }
}
