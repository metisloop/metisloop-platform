package metisloop.gateways.metis.app.api.account

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.account.LoginUserRequest
import metisloop.gateways.metis.api.account.loginUserResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.account.api.loginUserRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class LoginUserGateway(context: MetisContext) : BaseVerticle() {

    private val accountClient = context.accountServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.AccountAddress.LOGIN_USER_ADDRESS)
    }

    @MessageHandler
    suspend fun onLoginUserRequest(message: Message<LoginUserRequest>) {
        val request = message.body()
        logInfo("Received request to login user: $request")

        val response = accountClient.loginUser(loginUserRequest { this.subId = request.subId })

        message.reply(
            loginUserResponse {
                this.status = response.status
                if (response.hasUser()) {
                    this.user = asGatewayUser(response.user)
                }
                if (response.hasOrganization()) {
                    this.organization = asGatewayOrganization(response.organization)
                }
            }
        )
    }
}
