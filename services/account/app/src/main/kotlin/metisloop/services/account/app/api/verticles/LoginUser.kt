package metisloop.services.account.app.api.verticles

import com.clerk.backend_api.Clerk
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
class LoginUser(daoFactory: AccountDaoFactory, private val clerk: Clerk) : BaseVerticle() {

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
            // Fetch user details from Clerk using the subId (which is the Clerk user ID)
            val clerkUser =
                try {
                    val response = clerk.users().get(request.subId)
                    response.user().orElse(null)
                } catch (e: Exception) {
                    logError("Failed to fetch user from Clerk for sub_id: ${request.subId}", e)
                    null
                }

            if (clerkUser == null) {
                logError("User not found in Clerk for sub_id: ${request.subId}")
                message.reply(loginUserResponse { status = internalErrorStatus() })
                return
            }

            // Extract user details from Clerk
            val clerkEmail = clerkUser.emailAddresses().firstOrNull()?.emailAddress()
            val clerkFirstName = clerkUser.firstName().orElse(null)
            val clerkLastName = clerkUser.lastName().orElse(null)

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
                // User doesn't exist, create new user and organization using Clerk data
                logInfo("Creating new user and organization for sub_id: ${request.subId}")

                val userId = createUUID()
                val organizationId = createUUID()

                // Use Clerk data for organization name, fallback to default
                val organizationName =
                    clerkEmail?.let { email ->
                        email.substringAfter("@").substringBefore(".").replaceFirstChar {
                            it.uppercase()
                        } + " Organization"
                    } ?: "New Organization"

                transactionManager.withDaos(userDao, organizationDao) {
                    // Create organization first
                    organizationDao.insert(
                        organizationId = organizationId,
                        name = organizationName,
                        domain = null,
                        organizationStatus = "ORGANIZATION_STATUS_ACTIVATED",
                        onboardingStatus = "ONBOARDING_STATUS_NOT_STARTED",
                    )

                    // Create user with Clerk data
                    userDao.insert(
                        userId = userId,
                        subId = request.subId,
                        email = clerkEmail,
                        firstName = clerkFirstName,
                        lastName = clerkLastName,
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
