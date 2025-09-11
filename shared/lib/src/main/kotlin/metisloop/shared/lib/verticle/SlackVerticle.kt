package metisloop.shared.lib.verticle

import io.vertx.core.eventbus.EventBus
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.util.UUID
import kotlin.jvm.java
import metisloop.shared.lib.AlertSlackEvent
import metisloop.shared.lib.NotifySlackEvent
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.alertSlackEvent
import metisloop.shared.lib.notifySlackEvent
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.slf4j.LoggerFactory

@Suppress("unused")
class SlackVerticle(
    private val httpClient: OkHttpClient,
    private val notificationsWebHook: String,
    private val alertsWebHook: String,
) : BaseVerticle() {

    private val logger = LoggerFactory.getLogger(this::class.java)

    override fun resolveAddress(config: JsonObject): String =
        SharedConst.VerticleAddress.SLACK_ADDRESS

    @MessageHandler
    fun onNotifySlack(message: Message<NotifySlackEvent>) {
        val body = message.body()
        logInfo("Sending Notification message ${body.id} to slack: ${body.message}")
        sendMessage(body.message, notificationsWebHook)
    }

    @MessageHandler
    fun onAlertSlack(message: Message<AlertSlackEvent>) {
        val body = message.body()
        logInfo("Sending Alert message ${body.id} to slack: ${body.message}")
        sendMessage(body.message, alertsWebHook)
    }

    private fun sendMessage(message: String, webhookUrl: String) {
        val json = JsonObject().put("text", message).toString()
        val requestBody = json.toRequestBody("application/json".toMediaType())

        val request = Request.Builder().url(webhookUrl).post(requestBody).build()

        httpClient.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                logInfo("Message sent successfully")
            } else {
                logError("Failed to send message: ${response.code} ${response.message}")
            }
        }
    }
}

fun notifySlack(eventBus: EventBus, message: String) {
    val notifySlackEvent = notifySlackEvent {
        id = UUID.randomUUID().toString()
        this.message = message
    }
    eventBus.send(SharedConst.VerticleAddress.SLACK_ADDRESS, notifySlackEvent)
}

fun alertSlack(eventBus: EventBus, message: String) {
    val notifySlackEvent = alertSlackEvent {
        id = UUID.randomUUID().toString()
        this.message = message
    }
    eventBus.send(SharedConst.VerticleAddress.SLACK_ADDRESS, notifySlackEvent)
}
