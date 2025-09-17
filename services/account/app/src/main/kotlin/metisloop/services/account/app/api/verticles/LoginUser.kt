package metisloop.services.account.app.api.verticles

import com.github.dockerjava.api.exception.NotFoundException
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.account.api.LoginUserRequest
import metisloop.services.account.api.loginUserResponse
import metisloop.services.account.app.AccountConst.VerticleAddress
import metisloop.services.account.app.api.AccountMapper.toProtoOrganization
import metisloop.services.account.app.api.AccountMapper.toProtoUser
import metisloop.services.account.db.AccountDaoFactory
import metisloop.services.account.db.enums.OnboardingStatus
import metisloop.services.account.db.enums.OrganizationStatus
import metisloop.services.account.db.enums.UserRole
import metisloop.services.account.db.enums.UserStatus
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class LoginUser(daoFactory: AccountDaoFactory) : BaseAccountVerticle() {

    private val userDao = daoFactory.createUserDao()
    private val organizationDao = daoFactory.createOrganizationDao()
    private val transactionManager = daoFactory.createTransactionManager()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(VerticleAddress.LOGIN_USER_ADDRESS)
    }

    @MessageHandler
    suspend fun onLoginUserRequest(message: Message<LoginUserRequest>) {
        val request = message.body()
        val subjectId = request.subId

        logInfo("Received login request for sub_id: $subjectId")

        val authUser = fetchAuthUser(subjectId) ?: throw NotFoundException("Auth user not found")

        // First, try to find an existing user by subject ID
        val existingUser = userDao.findBySubId(subjectId)

        if (existingUser != null) {
            // User exists, fetch their organization
            logInfo("Found existing user with sub_id: $subjectId")
            val organization =
                organizationDao.findByOrganizationId(existingUser.organizationId!!)
                    ?: throw NotFoundException("Organization not found for user")

            val response = loginUserResponse {
                status = successStatus()
                user = toProtoUser(existingUser, authUser)
                this.organization = toProtoOrganization(organization)
            }
            message.reply(response)
        } else {
            // User doesn't exist, create new user and organization using Clerk data
            logInfo("Creating new user and organization for sub_id: $subjectId")

            val userId = createUUID()
            val organizationId = createUUID()

            // Default Org Name
            val organizationName = "New Organization"

            transactionManager.withDaos(userDao, organizationDao) {
                // Create organization first
                organizationDao.insert(
                    organizationId = organizationId,
                    name = organizationName,
                    domain = authUser.emailAddress.substringAfter("@"),
                    organizationStatus = OrganizationStatus.activated,
                    onboardingStatus = OnboardingStatus.not_started,
                )

                // Create user with Clerk data
                userDao.insert(
                    userId = userId,
                    subId = subjectId,
                    role = UserRole.admin, // First user is admin
                    status = UserStatus.activated,
                    organizationId = organizationId,
                )
            }

            // Fetch the created records to return
            val newUser = userDao.findByUserId(userId)
            val newOrganization = organizationDao.findByOrganizationId(organizationId)

            if (newUser != null && newOrganization != null) {
                logInfo("Successfully created new user and organization for sub_id: $subjectId")
                val response = loginUserResponse {
                    status = successStatus()
                    user = toProtoUser(newUser, authUser)
                    organization = toProtoOrganization(newOrganization)
                }
                message.reply(response)
            } else {
                logError("Failed to retrieve newly created user or organization")
                message.reply(loginUserResponse { status = internalErrorStatus() })
            }
        }
    }
}
