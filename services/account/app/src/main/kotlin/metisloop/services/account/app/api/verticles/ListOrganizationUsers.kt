package metisloop.services.account.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.account.api.ListOrganizationUsersRequest
import metisloop.services.account.api.listOrganizationUsersResponse
import metisloop.services.account.app.AccountConst
import metisloop.services.account.app.api.AccountMapper.toProtoUser
import metisloop.services.account.db.AccountDaoFactory
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ListOrganizationUsers(daoFactory: AccountDaoFactory) : BaseAccountVerticle() {

    private val userDao = daoFactory.createUserDao()
    private val organizationDao = daoFactory.createOrganizationDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(AccountConst.VerticleAddress.LIST_ORGANIZATION_USERS_ADDRESS)
    }

    @MessageHandler
    suspend fun onListOrganizationUsersRequest(message: Message<ListOrganizationUsersRequest>) {
        val request = message.body()
        val userId = message.headers()[SharedConst.BusHeader.USER_ID]!!
        logInfo(
            "Received request to list users for organization: ${request.organizationId} with user id $userId"
        )

        val validationError = validateListOrganizationUsersRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        // Verify organization exists first (optional, but good practice)

        organizationDao.findByOrganizationId(request.organizationId)
            ?: throw NotFoundException("Organization not found")

        // Fetch all users for the organization
        val users = userDao.findByOrganizationId(request.organizationId)

        logInfo("Found ${users.size} users for organization: ${request.organizationId}")

        val response = listOrganizationUsersResponse {
            status = successStatus()
            this.users.addAll(
                users.map {
                    val authUser =
                        fetchAuthUser(it.subjectId!!)
                            ?: throw NotFoundException("Auth user not found")
                    toProtoUser(it, authUser)
                }
            )
        }
        message.reply(response)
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
