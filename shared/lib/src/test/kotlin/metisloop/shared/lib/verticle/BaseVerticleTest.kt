package metisloop.shared.lib.verticle

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import io.vertx.junit5.VertxExtension
import io.vertx.junit5.VertxTestContext
import io.vertx.kotlin.coroutines.coAwait
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import metisloop.shared.lib.ScheduledEvent
import metisloop.shared.lib.TestFixtures
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(VertxExtension::class)
class BaseVerticleTest {

    class TestVerticle : BaseVerticle() {
        var receivedEvent: ScheduledEvent? = null

        override fun resolveAddresses(config: JsonObject) = buildList {
            add("test-verticle-address")
        }

        @MessageHandler
        suspend fun handleScheduledEvent(message: Message<ScheduledEvent>) {
            receivedEvent = message.body()
            message.reply("processed")
        }
    }

    @Test
    fun `should handle message with MessageHandler annotation`() = runBlocking {
        val testContext = VertxTestContext()
        val vertx = io.vertx.core.Vertx.vertx()

        try {
            val testVerticle = TestVerticle()
            vertx.deployVerticle(testVerticle).coAwait()

            val scheduledEvent = TestFixtures.createScheduledEvent(mapOf("test" to "value"))

            val response =
                vertx.eventBus().request<String>("test-verticle-address", scheduledEvent).coAwait()

            assertEquals("processed", response.body())
            assertEquals(scheduledEvent, testVerticle.receivedEvent)
            assertEquals("value", testVerticle.receivedEvent?.metadataMap?.get("test"))

            testContext.completeNow()
        } finally {
            vertx.close()
        }
    }

    @Test
    fun `should register message handlers on startup`() = runBlocking {
        val vertx = io.vertx.core.Vertx.vertx()

        try {
            val testVerticle = TestVerticle()
            vertx.deployVerticle(testVerticle).coAwait()

            // Send event and verify it was processed
            val scheduledEvent = TestFixtures.createScheduledEvent(mapOf("key" to "test"))

            val response =
                vertx.eventBus().request<String>("test-verticle-address", scheduledEvent).coAwait()

            assertEquals("processed", response.body())
            assertEquals("test", testVerticle.receivedEvent?.metadataMap?.get("key"))
        } finally {
            vertx.close()
        }
    }
}
