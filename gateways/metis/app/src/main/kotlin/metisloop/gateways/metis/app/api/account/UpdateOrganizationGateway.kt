package metisloop.gateways.metis.app.api.account

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.account.UpdateOrganizationRequest
import metisloop.gateways.metis.api.account.updateOrganizationResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.account.api.updateOrganizationRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class UpdateOrganizationGateway(context: MetisContext) : BaseVerticle() {

    private val accountClient = context.accountServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.AccountAddress.UPDATE_ORGANIZATION_ADDRESS)
    }

    @MessageHandler
    suspend fun onUpdateOrganizationRequest(message: Message<UpdateOrganizationRequest>) {
        val request = message.body()
        logInfo("Received request to update organization: $request")

        val response =
            accountClient.updateOrganization(
                message.headers(),
                updateOrganizationRequest {
                    this.organizationId = request.organizationId
                    this.updates =
                        this.updates
                            .toBuilder()
                            .apply {
                                if (request.updates.hasName()) {
                                    name = request.updates.name
                                }
                                if (request.updates.hasDomain()) {
                                    domain = request.updates.domain
                                }
                            }
                            .build()
                },
            )

        message.reply(
            updateOrganizationResponse {
                this.status = response.status
                if (response.hasOrganization()) {
                    this.organization = asGatewayOrganization(response.organization)
                }
            }
        )
    }
}
