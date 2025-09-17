package metisloop.services.account.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.account.api.LoginUserRequest
import metisloop.services.account.api.loginUserResponse
import metisloop.services.account.app.AccountConst
import metisloop.services.account.app.api.AccountMapper.toProtoOrganization
import metisloop.services.account.app.api.AccountMapper.toProtoUser
import metisloop.services.account.db.AccountDaoFactory
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class LoginUser(daoFactory: AccountDaoFactory) : BaseVerticle() {

    private val userDao = daoFactory.createUserDao()
    private val organizationDao = daoFactory.createOrganizationDao()
    private val transactionManager = daoFactory.createTransactionManager()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(AccountConst.VerticleAddress.LOGIN_USER_ADDRESS)
    }

    @MessageHandler
    fun onLoginUserRequest(message: Message<LoginUserRequest>) {
        val request = message.body()
        logInfo("Received login request for sub_id: ${request.subId}")

        try {
            // First, try to find an existing user by subject ID
            val existingUser = userDao.findBySubId(request.subId)

            if (existingUser != null) {
                // User exists, fetch their organization
                logInfo("Found existing user with sub_id: ${request.subId}")
                val organization =
                    organizationDao.findByOrganizationId(existingUser.organizationId!!)

                if (organization != null) {
                    val response = loginUserResponse {
                        status = successStatus()
                        user = toProtoUser(existingUser)
                        this.organization = toProtoOrganization(organization)
                    }
                    message.reply(response)
                } else {
                    logError("Organization not found for user: ${existingUser.userId}")
                    message.reply(loginUserResponse { status = internalErrorStatus() })
                }
            } else {
                // User doesn't exist, create new user and organization
                logInfo("Creating new user and organization for sub_id: ${request.subId}")

                val userId = createUUID()
                val organizationId = createUUID()

                // Extract basic info from sub_id if possible (this could be enhanced)
                val defaultName = "New Organization"
                val defaultDomain: String? = null

                transactionManager.withDaos(userDao, organizationDao) {
                    // Create organization first
                    organizationDao.insert(
                        organizationId = organizationId,
                        name = defaultName,
                        domain = defaultDomain,
                        organizationStatus = "ORGANIZATION_STATUS_ACTIVATED",
                        onboardingStatus = "ONBOARDING_STATUS_NOT_STARTED",
                    )

                    // Create user
                    userDao.insert(
                        userId = userId,
                        subId = request.subId,
                        email = null, // Could be extracted from sub_id if available
                        firstName = null,
                        lastName = null,
                        role = "USER_ROLE_ADMIN", // First user is admin
                        status = "USER_STATUS_ADMIN",
                        organizationId = organizationId,
                    )
                }

                // Fetch the created records to return
                val newUser = userDao.findByUserId(userId)
                val newOrganization = organizationDao.findByOrganizationId(organizationId)

                if (newUser != null && newOrganization != null) {
                    logInfo(
                        "Successfully created new user and organization for sub_id: ${request.subId}"
                    )
                    val response = loginUserResponse {
                        status = successStatus()
                        user = toProtoUser(newUser)
                        organization = toProtoOrganization(newOrganization)
                    }
                    message.reply(response)
                } else {
                    logError("Failed to retrieve newly created user or organization")
                    message.reply(loginUserResponse { status = internalErrorStatus() })
                }
            }
        } catch (e: Exception) {
            logError("Error during login process for sub_id: ${request.subId}", e)
            message.reply(loginUserResponse { status = internalErrorStatus() })
        }
    }
}
