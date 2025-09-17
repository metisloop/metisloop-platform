package metisloop.services.account.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.account.api.UpdateOrganizationRequest
import metisloop.services.account.api.updateOrganizationResponse
import metisloop.services.account.app.AccountConst
import metisloop.services.account.app.api.AccountMapper.toProtoOrganization
import metisloop.services.account.db.AccountDaoFactory
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.ext.notFoundStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class UpdateOrganization(daoFactory: AccountDaoFactory) : BaseVerticle() {

    private val organizationDao = daoFactory.createOrganizationDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(AccountConst.VerticleAddress.UPDATE_ORGANIZATION_ADDRESS)
    }

    @MessageHandler
    fun onUpdateOrganizationRequest(message: Message<UpdateOrganizationRequest>) {
        val request = message.body()
        logInfo("Received request to update organization: ${request.organizationId}")

        val validationError = validateUpdateOrganizationRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        try {
            // Check if organization exists first
            val existingOrganization = organizationDao.findByOrganizationId(request.organizationId)
            if (existingOrganization == null) {
                logInfo("Organization not found with ID: ${request.organizationId}")
                val response = updateOrganizationResponse { status = notFoundStatus() }
                message.reply(response)
                return
            }

            // Update organization with the provided values
            val updates = request.updates
            val newName = if (updates.hasName()) updates.name else null
            val newDomain = if (updates.hasDomain()) updates.domain else null

            organizationDao.update(
                organizationId = request.organizationId,
                name = newName ?: existingOrganization.name!!,
                domain = newDomain ?: existingOrganization.domain!!,
            )

            // Fetch updated organization
            val updatedOrganization = organizationDao.findByOrganizationId(request.organizationId)
            if (updatedOrganization != null) {
                logInfo("Successfully updated organization: ${request.organizationId}")
                val response = updateOrganizationResponse {
                    status = successStatus()
                    organization = toProtoOrganization(updatedOrganization)
                }
                message.reply(response)
            } else {
                logError("Failed to retrieve updated organization: ${request.organizationId}")
                message.reply(updateOrganizationResponse { status = internalErrorStatus() })
            }
        } catch (e: Exception) {
            logError("Error updating organization: ${request.organizationId}", e)
            message.reply(updateOrganizationResponse { status = internalErrorStatus() })
        }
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
