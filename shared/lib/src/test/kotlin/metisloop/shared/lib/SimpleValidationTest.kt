package metisloop.shared.lib

import io.grpc.Metadata
import io.vertx.core.Future
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import metisloop.shared.lib.ext.get
import metisloop.shared.lib.ext.getValue
import org.junit.jupiter.api.Test

/**
 * Simplified validation tests to ensure the comprehensive test infrastructure is working and the
 * core components can be instantiated and used properly.
 */
class SimpleValidationTest {

    @Test
    fun `TestFixtures should create valid configurations`() {
        val testConfig = TestFixtures.createTestConfig()
        val minimalConfig = TestFixtures.createMinimalConfig()

        assertNotNull(testConfig)
        assertNotNull(minimalConfig)
        assertTrue(testConfig.containsKey("grpc_server"))
        assertTrue(minimalConfig.containsKey("grpc_server"))
    }

    @Test
    fun `TestFixtures should create valid proto events`() {
        val notifyEvent = TestFixtures.createNotifySlackEvent("test message")
        val alertEvent = TestFixtures.createAlertSlackEvent("alert message")
        val scheduledEvent = TestFixtures.createScheduledEvent(mapOf("key" to "value"))

        assertNotNull(notifyEvent)
        assertNotNull(alertEvent)
        assertNotNull(scheduledEvent)
        assertEquals("test message", notifyEvent.message)
        assertEquals("alert message", alertEvent.message)
        assertTrue(scheduledEvent.metadataMap.containsKey("key"))
    }

    @Test
    fun `MockFactory should create valid mocks`() {
        val mockServerCall = MockFactory.createMockServerCall()
        val mockHandler = MockFactory.createMockServerCallHandler()
        val mockMetadata = MockFactory.createMockMetadata(mapOf("test" to "value"))
        val mockHttpClient = MockFactory.createMockOkHttpClient()

        assertNotNull(mockServerCall)
        assertNotNull(mockHandler)
        assertNotNull(mockMetadata)
        assertNotNull(mockHttpClient)
    }

    @Test
    fun `FutureExt get should work with successful futures`() {
        val future = Future.succeededFuture("test-result")
        val result = future.get()
        assertEquals("test-result", result)
    }

    @Test
    fun `MetadataExt getValue should work with metadata`() {
        val metadata = Metadata()
        metadata.put(Metadata.Key.of("test-header", Metadata.ASCII_STRING_MARSHALLER), "test-value")

        val result = metadata.getValue("test-header")
        assertEquals("test-value", result)
    }

    @Test
    fun `ErrorResponses should have valid constants`() {
        assertNotNull(ErrorResponses.INTERNAL_ERROR_RESPONSE)
        assertNotNull(ErrorResponses.REQUEST_ERROR_RESPONSE)
        assertEquals(500, ErrorResponses.INTERNAL_ERROR_RESPONSE.code)
        assertEquals(501, ErrorResponses.REQUEST_ERROR_RESPONSE.code)
    }

    @Test
    fun `SharedConst should have valid constants`() {
        assertEquals("service_config.json", SharedConst.Config.SERVICE_CONFIG)
        assertEquals("slack", SharedConst.VerticleAddress.SLACK_ADDRESS)
        assertNotNull(SharedConst.Env.SLACK_WEBHOOK_NOTIFICATIONS)
        assertNotNull(SharedConst.Env.SLACK_WEBHOOK_ALERTS)
    }
}
