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

        const val DB_HOST = "DB_HOST"
        const val DB_PORT = "DB_PORT"
        const val DB_USER = "DB_USER"
        const val DB_PASSWORD = "DB_PASSWORD"
        const val DB_NAME = "DB_NAME"

        const val APP_NAME = "APP_NAME"

        const val MODEL_PROMPTS_BUCKET = "MODEL_PROMPTS_BUCKET"
    }

    object AuthHeader {
        const val SERVICE_USER_ID = "user-id"
        const val GATEWAY_USER_HEADER = "metis-user-id"
    }

    object BusHeader {
        const val USER_ID = "user-id"
        const val STREAM_REPLY_ADDRESS = "stream-reply-address"
    }
}
