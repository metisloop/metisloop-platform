package metisloop.services.account.app.api.verticles

import metisloop.services.account.app.AccountConst.VerticleAddress
import metisloop.services.account.app.AuthUser
import metisloop.services.account.app.AuthUserResponse
import metisloop.services.account.app.authUserRequest
import metisloop.shared.lib.verticle.BaseVerticle

abstract class BaseAccountVerticle : BaseVerticle() {

    protected suspend fun fetchAuthUser(subjectId: String): AuthUser? {
        val request = authUserRequest { this.subjectId = subjectId }
        val response = request<AuthUserResponse>(VerticleAddress.USER_CACHE_ADDRESS, request)
        if (!response.success) {
            return null
        }
        return response.user
    }
}
