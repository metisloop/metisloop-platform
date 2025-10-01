package metisloop.gateways.metis.app.api.account

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.account.GetOrganizationRequest
import metisloop.gateways.metis.api.account.getOrganizationResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.account.api.getOrganizationRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GetOrganizationGateway(context: MetisContext) : BaseVerticle() {

    private val accountClient = context.accountServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.AccountAddress.GET_ORGANIZATION_ADDRESS)
    }

    @MessageHandler
    suspend fun onGetOrganizationRequest(message: Message<GetOrganizationRequest>) {
        val request = message.body()
        logInfo("Received request to get organization: $request")

        val response =
            accountClient.getOrganization(
                message.headers(),
                getOrganizationRequest { this.id = request.id },
            )

        message.reply(
            getOrganizationResponse {
                this.status = response.status
                if (response.hasOrganization()) {
                    this.organization = asGatewayOrganization(response.organization)
                }
            }
        )
    }
}
