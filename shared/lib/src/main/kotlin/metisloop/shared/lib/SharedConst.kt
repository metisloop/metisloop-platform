package metisloop.shared.lib

object SharedConst {

    object Config {
        const val SERVICE_CONFIG = "service_config.json"
    }

    object VerticleAddress {
        const val SLACK_ADDRESS = "slack"
    }

    object Env {
        const val SLACK_WEBHOOK_NOTIFICATIONS = "SLACK_WEBHOOK_NOTIFICATIONS"
        const val SLACK_WEBHOOK_ALERTS = "SLACK_WEBHOOK_ALERTS"

        const val JDBC_URL = "JDBC_URL"
        const val JDBC_USER = "JDBC_USER"
        const val JDBC_PASSWORD = "JDBC_PASSWORD"

        const val APP_NAME = "APP_NAME"
    }

    object Headers {
        const val GATEWAY_USER_ID_HEADER = "metis-user-id"
        const val SERVICE_USER_ID_HEADER = "user-id"
    }
}
