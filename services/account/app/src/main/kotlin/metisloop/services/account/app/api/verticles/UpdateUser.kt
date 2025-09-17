package metisloop.services.account.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.account.api.UpdateUserRequest
import metisloop.services.account.api.updateUserResponse
import metisloop.services.account.app.AccountConst
import metisloop.services.account.app.api.AccountMapper.fromProtoUserRole
import metisloop.services.account.app.api.AccountMapper.toProtoUser
import metisloop.services.account.db.AccountDaoFactory
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.ext.notFoundStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class UpdateUser(daoFactory: AccountDaoFactory) : BaseVerticle() {

    private val userDao = daoFactory.createUserDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(AccountConst.VerticleAddress.UPDATE_USER_ADDRESS)
    }

    @MessageHandler
    fun onUpdateUserRequest(message: Message<UpdateUserRequest>) {
        val request = message.body()
        logInfo("Received request to update user: ${request.userId}")

        val validationError = validateUpdateUserRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        try {
            // Check if user exists first
            val existingUser = userDao.findByUserId(request.userId)
            if (existingUser == null) {
                logInfo("User not found with ID: ${request.userId}")
                val response = updateUserResponse { status = notFoundStatus() }
                message.reply(response)
                return
            }

            // Update user with the provided role
            val updates = request.updates
            val newRole =
                if (updates.hasRole()) {
                    fromProtoUserRole(updates.role)
                } else null

            userDao.update(userId = request.userId, role = newRole)

            // Fetch updated user
            val updatedUser = userDao.findByUserId(request.userId)
            if (updatedUser != null) {
                logInfo("Successfully updated user: ${request.userId}")
                val response = updateUserResponse {
                    status = successStatus()
                    user = toProtoUser(updatedUser)
                }
                message.reply(response)
            } else {
                logError("Failed to retrieve updated user: ${request.userId}")
                message.reply(updateUserResponse { status = internalErrorStatus() })
            }
        } catch (e: Exception) {
            logError("Error updating user: ${request.userId}", e)
            message.reply(updateUserResponse { status = internalErrorStatus() })
        }
    }

    private fun validateUpdateUserRequest(request: UpdateUserRequest): String? {
        if (request.userId.isBlank()) {
            return "User ID cannot be empty"
        }
        if (!request.hasUpdates()) {
            return "Updates must be provided"
        }
        return null
    }
}
