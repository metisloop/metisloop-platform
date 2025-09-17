package metisloop.services.account.app

object AccountConst {

    object Config {
        const val APP_CONFIG = "account_config.json"
    }

    object VerticleAddress {
        const val USER_CACHE_ADDRESS = "account.user_cache.address"
        const val LOGIN_USER_ADDRESS = "account.login.address"
        const val GET_USER_ADDRESS = "account.getUser.address"
        const val UPDATE_USER_ADDRESS = "account.updateUser.address"
        const val GET_ORGANIZATION_ADDRESS = "account.getOrganization.address"
        const val UPDATE_ORGANIZATION_ADDRESS = "account.updateOrganization.address"
        const val LIST_ORGANIZATION_USERS_ADDRESS = "account.listOrganizationUsers.address"
    }
}
