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

    object Header {
        const val USER_ID = "user-id"
        const val STREAM_REPLY_ADDRESS = "stream-reply-address"

        const val GATEWAY_USER_HEADER = "metis-user-id"
    }
}
