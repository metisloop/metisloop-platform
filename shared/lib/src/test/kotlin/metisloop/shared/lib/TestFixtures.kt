package metisloop.shared.lib

import io.vertx.core.json.JsonObject
import java.util.UUID
import metisloop.shared.proto.AlertSlackEvent
import metisloop.shared.proto.NotifySlackEvent
import metisloop.shared.proto.ScheduledEvent
import metisloop.shared.proto.alertSlackEvent
import metisloop.shared.proto.notifySlackEvent
import metisloop.shared.proto.scheduledEvent

object TestFixtures {

    fun createTestConfig(): JsonObject {
        return JsonObject()
            .put("grpc_server", JsonObject().put("port", 9090))
            .put(
                "SLACK_WEBHOOK_NOTIFICATIONS",
                "https://hooks.slack.com/services/test/notifications",
            )
            .put("SLACK_WEBHOOK_ALERTS", "https://hooks.slack.com/services/test/alerts")
    }

    fun createMinimalConfig(): JsonObject {
        return JsonObject().put("grpc_server", JsonObject().put("port", 9091))
    }

    fun createNotifySlackEvent(message: String = "Test notification"): NotifySlackEvent {
        return notifySlackEvent {
            id = UUID.randomUUID().toString()
            this.message = message
        }
    }

    fun createAlertSlackEvent(message: String = "Test alert"): AlertSlackEvent {
        return alertSlackEvent {
            id = UUID.randomUUID().toString()
            this.message = message
        }
    }

    fun createScheduledEvent(
        metadata: Map<String, String> = mapOf("type" to "test")
    ): ScheduledEvent {
        return scheduledEvent {
            id = UUID.randomUUID().toString()
            this.metadata.putAll(metadata)
        }
    }

    object Addresses {
        const val TEST_VERTICLE = "test.verticle"
        const val ECHO_VERTICLE = "echo.verticle"
        const val STREAM_ADDRESS = "test.stream"
    }

    object Messages {
        const val SUCCESS_MESSAGE = "Operation completed successfully"
        const val ERROR_MESSAGE = "Test error occurred"
        const val NOTIFICATION_MESSAGE = "Test notification sent"
        const val ALERT_MESSAGE = "Critical test alert"
    }
}
