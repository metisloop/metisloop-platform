package metisloop.services.account.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.account.api.UpdateUserRequest
import metisloop.services.account.api.updateUserResponse
import metisloop.services.account.app.AccountConst
import metisloop.services.account.app.api.AccountMapper.fromProtoUserRole
import metisloop.services.account.app.api.AccountMapper.toProtoUser
import metisloop.services.account.db.AccountDaoFactory
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class UpdateUser(daoFactory: AccountDaoFactory) : BaseAccountVerticle() {

    private val userDao = daoFactory.createUserDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(AccountConst.VerticleAddress.UPDATE_USER_ADDRESS)
    }

    @MessageHandler
    suspend fun onUpdateUserRequest(message: Message<UpdateUserRequest>) {
        val request = message.body()
        logInfo("Received request to update user: ${request.userId}")

        val validationError = validateUpdateUserRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        // Check if user exists first
        val existingUser =
            userDao.findByUserId(request.userId) ?: throw NotFoundException("User not found")

        val authUser =
            fetchAuthUser(existingUser.subjectId!!)
                ?: throw NotFoundException("Auth user not found")

        // Update user with the provided role
        val updates = request.updates
        val newRole =
            if (updates.hasRole()) {
                fromProtoUserRole(updates.role)
            } else existingUser.role!!

        userDao.update(userId = request.userId, role = newRole)

        // Fetch updated user
        val updatedUser =
            userDao.findByUserId(request.userId) ?: throw NotFoundException("User not found")

        logInfo("Successfully updated user: ${request.userId}")
        notifySlack("User ${request.userId} updated", ":male-technologist:")
        val response = updateUserResponse {
            status = successStatus()
            user = toProtoUser(updatedUser, authUser)
        }
        message.reply(response)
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
