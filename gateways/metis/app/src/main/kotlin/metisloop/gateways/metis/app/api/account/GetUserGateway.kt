package metisloop.gateways.metis.app.api.account

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.account.GetUserRequest
import metisloop.gateways.metis.api.account.getUserResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.account.api.getUserRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GetUserGateway(context: MetisContext) : BaseVerticle() {

    private val accountClient = context.accountServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.AccountAddress.GET_USER_ADDRESS)
    }

    @MessageHandler
    suspend fun onGetUserRequest(message: Message<GetUserRequest>) {
        val request = message.body()
        logInfo("Received request to get user: $request")

        val response =
            accountClient.getUser(message.headers(), getUserRequest { this.id = request.id })

        message.reply(
            getUserResponse {
                this.status = response.status
                if (response.hasUser()) {
                    this.user = asGatewayUser(response.user)
                }
            }
        )
    }
}
