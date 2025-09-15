package metisloop.shared.lib.verticle

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.lang.management.ManagementFactory
import kotlin.time.Duration.Companion.minutes
import metisloop.shared.lib.ScheduledEvent
import metisloop.shared.lib.scheduledEvent

class SystemVerticle : BaseVerticle() {

    override fun resolveAddresses(config: JsonObject) = buildList { add(myVerticleId()) }

    override suspend fun onStarted(config: JsonObject) {
        super.onStarted(config)
        notifySlack("${appName()} started", ":white_check_mark:")

        schedulePeriodic(1.minutes, scheduledEvent {})
    }

    @Suppress("unused")
    @MessageHandler
    fun onScheduledEvent(message: Message<ScheduledEvent>) {
        val osBean = ManagementFactory.getOperatingSystemMXBean()
        val runtime = Runtime.getRuntime()

        val cpuLoad = osBean.systemLoadAverage
        val currentFreeMemoryMB = runtime.freeMemory() / (1024 * 1024)
        val totalMemoryMB = runtime.totalMemory() / (1024 * 1024)
        val maxMemoryMB = runtime.maxMemory() / (1024 * 1024)
        val usedMemoryMB = totalMemoryMB - currentFreeMemoryMB
        val totalFreeMemory = maxMemoryMB - usedMemoryMB

        val stringBuilder = StringBuilder()
        stringBuilder.appendLine("JVM Metrics:")
        stringBuilder.appendLine("CPU Load: $cpuLoad")
        stringBuilder.appendLine("Used Memory: $usedMemoryMB MB")
        stringBuilder.appendLine("Free Memory: $totalFreeMemory MB")
        stringBuilder.appendLine("Max Memory: $maxMemoryMB MB")
        logInfo(stringBuilder.toString())
    }
}
