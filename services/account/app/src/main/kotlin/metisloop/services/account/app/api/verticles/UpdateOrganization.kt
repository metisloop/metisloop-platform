package metisloop.services.account.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.account.api.UpdateOrganizationRequest
import metisloop.services.account.api.updateOrganizationResponse
import metisloop.services.account.app.AccountConst
import metisloop.services.account.app.api.AccountMapper.toProtoOrganization
import metisloop.services.account.db.AccountDaoFactory
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class UpdateOrganization(daoFactory: AccountDaoFactory) : BaseVerticle() {

    private val organizationDao = daoFactory.createOrganizationDao()
    private val transactionManager = daoFactory.createTransactionManager()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(AccountConst.VerticleAddress.UPDATE_ORGANIZATION_ADDRESS)
    }

    @MessageHandler
    fun onUpdateOrganizationRequest(message: Message<UpdateOrganizationRequest>) {
        val request = message.body()

        val organizationId = request.organizationId
        logInfo("Received request to update organization: $organizationId")

        val validationError = validateUpdateOrganizationRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        // Check if organization exists first
        val existingOrganization =
            organizationDao.findByOrganizationId(organizationId)
                ?: throw NotFoundException("Organization not found")

        // Update organization with the provided values
        val updates = request.updates
        val newName = if (updates.hasName()) updates.name else null
        val newDomain = if (updates.hasDomain()) updates.domain else null

        transactionManager.withDaos(organizationDao) {
            organizationDao.update(
                organizationId = organizationId,
                name = newName ?: existingOrganization.name!!,
                domain = newDomain ?: existingOrganization.domain!!,
            )
            if (newName != null) {
                organizationDao.markAsOnboarded(organizationId)
            }
        }

        // Fetch updated organization
        val updatedOrganization =
            organizationDao.findByOrganizationId(organizationId)
                ?: throw NotFoundException("Organization not found")
        logInfo("Successfully updated organization: $organizationId")
        notifySlack("Organization $newName updated", ":office:")
        val response = updateOrganizationResponse {
            status = successStatus()
            organization = toProtoOrganization(updatedOrganization)
        }
        message.reply(response)
    }

    private fun validateUpdateOrganizationRequest(request: UpdateOrganizationRequest): String? {
        if (request.organizationId.isBlank()) {
            return "Organization ID cannot be empty"
        }
        if (!request.hasUpdates()) {
            return "Updates must be provided"
        }
        return null
    }
}
