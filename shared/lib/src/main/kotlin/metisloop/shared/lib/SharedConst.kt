package metisloop.shared.lib

object SharedConst {

    object Env {
        const val JDBC_URL = "JDBC_URL"
        const val JDBC_USER = "JDBC_USER"
        const val JDBC_PASSWORD = "JDBC_PASSWORD"
        const val SLACK_WEBHOOK_NOTIFICATIONS = "SLACK_WEBHOOK_NOTIFICATIONS"
        const val SLACK_WEBHOOK_ALERTS = "SLACK_WEBHOOK_ALERTS"
        const val KAFKA_BOOTSTRAP_SERVERS = "KAFKA_BOOTSTRAP_SERVERS"
        const val GITHUB_TOKEN = "GITHUB_TOKEN"
    }

    object Config {
        const val SERVICE_CONFIG = "service_config.json"
    }

    object VerticleAddress {
        const val SLACK_ADDRESS = "slack_address"
        const val KAFKA_PRODUCER = "kafka_producer"
    }

    object KafkaKey {
        const val PAYLOAD = "payload"
    }
}
