package metisloop.services.account.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.account.api.GetUserRequest
import metisloop.services.account.api.getUserResponse
import metisloop.services.account.app.AccountConst.VerticleAddress
import metisloop.services.account.app.api.AccountMapper.toProtoUser
import metisloop.services.account.db.AccountDaoFactory
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GetUser(daoFactory: AccountDaoFactory) : BaseAccountVerticle() {

    private val userDao = daoFactory.createUserDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(VerticleAddress.GET_USER_ADDRESS)
    }

    @MessageHandler
    suspend fun onGetUserRequest(message: Message<GetUserRequest>) {
        val request = message.body()
        logInfo("Received request to get user: ${request.id}")

        val validationError = validateGetUserRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        val user = userDao.findByUserId(request.id) ?: throw NotFoundException("User not found")

        val authUser =
            fetchAuthUser(user.subjectId!!) ?: throw NotFoundException("Auth User not found")

        message.reply(
            getUserResponse {
                status = successStatus()
                this.user = toProtoUser(user, authUser)
            }
        )
    }

    private fun validateGetUserRequest(request: GetUserRequest): String? {
        if (request.id.isBlank()) {
            return "User ID cannot be empty"
        }
        return null
    }
}
