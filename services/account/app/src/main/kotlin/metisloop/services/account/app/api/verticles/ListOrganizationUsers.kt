package metisloop.services.account.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.account.api.ListOrganizationUsersRequest
import metisloop.services.account.api.listOrganizationUsersResponse
import metisloop.services.account.app.AccountConst
import metisloop.services.account.app.api.AccountMapper.toProtoUser
import metisloop.services.account.db.AccountDaoFactory
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ListOrganizationUsers(daoFactory: AccountDaoFactory) : BaseVerticle() {

    private val userDao = daoFactory.createUserDao()
    private val organizationDao = daoFactory.createOrganizationDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(AccountConst.VerticleAddress.LIST_ORGANIZATION_USERS_ADDRESS)
    }

    @MessageHandler
    fun onListOrganizationUsersRequest(message: Message<ListOrganizationUsersRequest>) {
        val request = message.body()
        logInfo("Received request to list users for organization: ${request.organizationId}")

        val validationError = validateListOrganizationUsersRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        try {
            // Verify organization exists first (optional, but good practice)
            val organization = organizationDao.findByOrganizationId(request.organizationId)
            if (organization == null) {
                logInfo("Organization not found with ID: ${request.organizationId}")
                // Still return empty list instead of error - this could be a design choice
                val response = listOrganizationUsersResponse {
                    status = successStatus()
                    // users list will be empty by default
                }
                message.reply(response)
                return
            }

            // Fetch all users for the organization
            val users = userDao.findByOrganizationId(request.organizationId)

            logInfo("Found ${users.size} users for organization: ${request.organizationId}")

            val response = listOrganizationUsersResponse {
                status = successStatus()
                this.users.addAll(users.map { toProtoUser(it) })
            }
            message.reply(response)
        } catch (e: Exception) {
            logError("Error listing users for organization: ${request.organizationId}", e)
            message.reply(listOrganizationUsersResponse { status = internalErrorStatus() })
        }
    }

    private fun validateListOrganizationUsersRequest(
        request: ListOrganizationUsersRequest
    ): String? {
        if (request.organizationId.isBlank()) {
            return "Organization ID cannot be empty"
        }
        return null
    }
}
