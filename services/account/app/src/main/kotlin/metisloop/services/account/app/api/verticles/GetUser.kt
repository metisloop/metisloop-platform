package metisloop.services.account.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.account.api.GetUserRequest
import metisloop.services.account.api.getUserResponse
import metisloop.services.account.app.AccountConst
import metisloop.services.account.app.api.AccountMapper.toProtoUser
import metisloop.services.account.db.AccountDaoFactory
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.ext.notFoundStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GetUser(daoFactory: AccountDaoFactory) : BaseVerticle() {

    private val userDao = daoFactory.createUserDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(AccountConst.VerticleAddress.GET_USER_ADDRESS)
    }

    @MessageHandler
    fun onGetUserRequest(message: Message<GetUserRequest>) {
        val request = message.body()
        logInfo("Received request to get user: ${request.id}")

        val validationError = validateGetUserRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        try {
            val user = userDao.findByUserId(request.id)

            if (user != null) {
                val response = getUserResponse {
                    status = successStatus()
                    this.user = toProtoUser(user)
                }
                message.reply(response)
            } else {
                logInfo("User not found with ID: ${request.id}")
                val response = getUserResponse { status = notFoundStatus() }
                message.reply(response)
            }
        } catch (e: Exception) {
            logError("Error retrieving user with ID: ${request.id}", e)
            message.reply(getUserResponse { status = internalErrorStatus() })
        }
    }

    private fun validateGetUserRequest(request: GetUserRequest): String? {
        if (request.id.isBlank()) {
            return "User ID cannot be empty"
        }
        return null
    }
}
