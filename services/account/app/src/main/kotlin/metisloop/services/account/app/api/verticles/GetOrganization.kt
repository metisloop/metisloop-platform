package metisloop.services.account.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.account.api.GetOrganizationRequest
import metisloop.services.account.api.getOrganizationResponse
import metisloop.services.account.app.AccountConst
import metisloop.services.account.app.api.AccountMapper.toProtoOrganization
import metisloop.services.account.db.AccountDaoFactory
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GetOrganization(daoFactory: AccountDaoFactory) : BaseVerticle() {

    private val organizationDao = daoFactory.createOrganizationDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(AccountConst.VerticleAddress.GET_ORGANIZATION_ADDRESS)
    }

    @MessageHandler
    fun onGetOrganizationRequest(message: Message<GetOrganizationRequest>) {
        val request = message.body()
        logInfo("Received request to get organization: ${request.id}")

        val validationError = validateGetOrganizationRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        val organization =
            organizationDao.findByOrganizationId(request.id)
                ?: throw NotFoundException("Organization not found")

        val response = getOrganizationResponse {
            status = successStatus()
            this.organization = toProtoOrganization(organization)
        }
        message.reply(response)
    }

    private fun validateGetOrganizationRequest(request: GetOrganizationRequest): String? {
        if (request.id.isBlank()) {
            return "Organization ID cannot be empty"
        }
        return null
    }
}
