package metisloop.services.account.app.api.verticles

import com.clerk.backend_api.Clerk
import com.clerk.backend_api.models.components.User
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlin.jvm.optionals.getOrNull
import metisloop.services.account.app.AccountConst
import metisloop.services.account.app.AuthUserRequest
import metisloop.services.account.app.authUser
import metisloop.services.account.app.authUserResponse
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("UNUSED")
class AuthUserCache(private val clerk: Clerk) : BaseVerticle() {

    private val userCache = mutableMapOf<String, User>()
    private val sinBin = mutableSetOf<String>()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(AccountConst.VerticleAddress.USER_CACHE_ADDRESS)
    }

    @MessageHandler
    fun onAuthUserRequest(message: Message<AuthUserRequest>) {
        val request = message.body()
        val subjectId = request.subjectId

        if (sinBin.contains(subjectId)) {
            logInfo("Subject ID $subjectId is in sin bin - returning false immediately")
            return message.reply(authUserResponse { this.success = false })
        }

        var cachedUser = userCache[subjectId]
        if (cachedUser == null) {
            logInfo("Cache miss on $subjectId - fetching user")
            cachedUser = fetchAuthUser(subjectId)
            if (cachedUser == null) {
                logInfo("Failed to fetch user for $subjectId - adding to sin bin")
                sinBin.add(subjectId)
                return message.reply(authUserResponse { this.success = false })
            }
            userCache[subjectId] = cachedUser
        }

        logInfo("Found auth user for $subjectId")
        return message.reply(
            authUserResponse {
                this.success = true
                this.user = asAuthUser(cachedUser)
            }
        )
    }

    private fun fetchAuthUser(subjectId: String): User? =
        clerk.users().get(subjectId).user().getOrNull()

    private fun asAuthUser(user: User) = authUser {
        this.emailAddress = user.emailAddresses().firstOrNull()?.emailAddress() ?: ""
        this.firstName = user.firstName().orElseGet { "" }
        this.lastName = user.lastName().orElseGet { "" }
    }
}
