package metisloop.shared.lib.app

import io.vertx.config.ConfigRetriever
import io.vertx.config.ConfigRetrieverOptions
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import io.vertx.junit5.VertxExtension
import io.vertx.junit5.VertxTestContext
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(VertxExtension::class)
class AppConfigTest {

    private lateinit var vertx: Vertx
    private lateinit var tempDir: Path

    @BeforeEach
    fun setUp() {
        vertx = Vertx.vertx()
        tempDir = Files.createTempDirectory("config-test")
    }

    @AfterEach
    fun tearDown(testContext: VertxTestContext) {
        // Clean up temp files
        tempDir.toFile().deleteRecursively()
        // Clean up system properties
        System.clearProperty("TEST_HOST")
        System.clearProperty("DB_HOST")
        System.clearProperty("DB_PORT")
        System.clearProperty("DB_NAME")
        System.clearProperty("API_KEY")
        System.clearProperty("API_URL")
        System.clearProperty("BROWSERUSE_SERVICE_HOST")
        System.clearProperty("DB_USER")
        System.clearProperty("APP_PORT")
        System.clearProperty("DEBUG_MODE")
        vertx.close().onComplete(testContext.succeedingThenComplete())
    }

    @Test
    fun `createEnvFileStore should create ConfigStoreOptions with correct type and path`() {
        val path = "test-config.json"
        val store = createEnvFileStore(path)

        assertEquals("file-env", store.type)
        assertEquals(path, store.config.getString("path"))
    }

    @Test
    fun `FileEnvConfigStoreFactory should have correct name`() {
        val factory = FileEnvConfigStoreFactory()
        assertEquals("file-env", factory.name())
    }

    @Test
    fun `FileEnvConfigStoreFactory should create FileEnvConfigStore`() {
        val factory = FileEnvConfigStoreFactory()
        val config = JsonObject().put("path", "test.json")
        val store = factory.create(vertx, config)

        assertNotNull(store)
    }

    @Test
    fun `FileEnvConfigStore should interpolate environment variables with defaults`(
        testContext: VertxTestContext
    ) {
        // Create test config file
        val configFile = tempDir.resolve("test-config.json").toFile()
        val configContent =
            """
        {
            "service": {
                "host": "${'$'}{TEST_HOST:localhost}",
                "port": "${'$'}{TEST_PORT:8080}",
                "name": "test-service"
            }
        }
        """
                .trimIndent()
        configFile.writeText(configContent)

        // Set environment variable via system property for testing
        System.setProperty("TEST_HOST", "example.com")

        val options = ConfigRetrieverOptions().addStore(createEnvFileStore(configFile.absolutePath))

        val retriever = ConfigRetriever.create(vertx, options)

        retriever
            .getConfig()
            .onComplete(
                testContext.succeeding { config ->
                    testContext.verify {
                        assertEquals(
                            "example.com",
                            config.getJsonObject("service").getString("host"),
                        )
                        assertEquals("8080", config.getJsonObject("service").getString("port"))
                        assertEquals(
                            "test-service",
                            config.getJsonObject("service").getString("name"),
                        )
                    }
                    testContext.completeNow()
                }
            )
    }

    @Test
    fun `FileEnvConfigStore should handle missing environment variables with defaults`(
        testContext: VertxTestContext
    ) {
        // Create test config file
        val configFile = tempDir.resolve("missing-env-config.json").toFile()
        val configContent =
            """
        {
            "database": {
                "host": "${'$'}{DB_HOST:localhost}",
                "port": "${'$'}{DB_PORT:5432}",
                "name": "${'$'}{DB_NAME:testdb}"
            }
        }
        """
                .trimIndent()
        configFile.writeText(configContent)

        // Don't set any environment variables - should use all defaults
        System.clearProperty("DB_HOST")
        System.clearProperty("DB_PORT")
        System.clearProperty("DB_NAME")

        val options = ConfigRetrieverOptions().addStore(createEnvFileStore(configFile.absolutePath))

        val retriever = ConfigRetriever.create(vertx, options)

        retriever
            .getConfig()
            .onComplete(
                testContext.succeeding { config ->
                    testContext.verify {
                        val database = config.getJsonObject("database")
                        assertEquals("localhost", database.getString("host"))
                        assertEquals("5432", database.getString("port"))
                        assertEquals("testdb", database.getString("name"))
                    }
                    testContext.completeNow()
                }
            )
    }

    @Test
    fun `FileEnvConfigStore should handle environment variables without defaults`(
        testContext: VertxTestContext
    ) {
        // Create test config file
        val configFile = tempDir.resolve("no-default-config.json").toFile()
        val configContent =
            """
        {
            "api": {
                "key": "${'$'}{API_KEY}",
                "url": "${'$'}{API_URL:https://api.example.com}"
            }
        }
        """
                .trimIndent()
        configFile.writeText(configContent)

        // Set API_KEY but not API_URL (should use default for API_URL)
        System.setProperty("API_KEY", "secret-key-123")
        System.clearProperty("API_URL")

        val options = ConfigRetrieverOptions().addStore(createEnvFileStore(configFile.absolutePath))

        val retriever = ConfigRetriever.create(vertx, options)

        retriever
            .getConfig()
            .onComplete(
                testContext.succeeding { config ->
                    testContext.verify {
                        val api = config.getJsonObject("api")
                        assertEquals("secret-key-123", api.getString("key"))
                        assertEquals("https://api.example.com", api.getString("url"))
                    }
                    testContext.completeNow()
                }
            )
    }

    @Test
    fun `FileEnvConfigStore should handle nested objects with interpolation`(
        testContext: VertxTestContext
    ) {
        // Create test config file similar to service_config.json
        val configFile = tempDir.resolve("nested-config.json").toFile()
        val configContent =
            """
        {
            "services": {
                "browser_use": {
                    "host": "${'$'}{BROWSERUSE_SERVICE_HOST:browseruse}",
                    "port": "${'$'}{BROWSERUSE_SERVICE_PORT:8110}"
                },
                "database": {
                    "host": "${'$'}{DB_HOST:localhost}",
                    "credentials": {
                        "username": "${'$'}{DB_USER:admin}",
                        "password": "${'$'}{DB_PASS:secret}"
                    }
                }
            }
        }
        """
                .trimIndent()
        configFile.writeText(configContent)

        // Set some environment variables
        System.setProperty("BROWSERUSE_SERVICE_HOST", "metis-browseruse-abc123.a.run.app")
        System.setProperty("DB_USER", "myuser")

        val options = ConfigRetrieverOptions().addStore(createEnvFileStore(configFile.absolutePath))

        val retriever = ConfigRetriever.create(vertx, options)

        retriever
            .getConfig()
            .onComplete(
                testContext.succeeding { config ->
                    testContext.verify {
                        val services = config.getJsonObject("services")

                        val browserUse = services.getJsonObject("browser_use")
                        assertEquals(
                            "metis-browseruse-abc123.a.run.app",
                            browserUse.getString("host"),
                        )
                        assertEquals("8110", browserUse.getString("port"))

                        val database = services.getJsonObject("database")
                        assertEquals("localhost", database.getString("host"))
                        val credentials = database.getJsonObject("credentials")
                        assertEquals("myuser", credentials.getString("username"))
                        assertEquals("secret", credentials.getString("password"))
                    }
                    testContext.completeNow()
                }
            )
    }

    @Test
    fun `FileEnvConfigStore should handle missing file`(testContext: VertxTestContext) {
        val factory = FileEnvConfigStoreFactory()
        val config = JsonObject().put("path", "non-existent-file.json")
        val store = factory.create(vertx, config)

        store
            .get()
            .onComplete(
                testContext.failing { throwable ->
                    testContext.verify {
                        assertTrue(
                            throwable.message!!.contains("non-existent-file.json") ||
                                throwable is java.nio.file.NoSuchFileException
                        )
                    }
                    testContext.completeNow()
                }
            )
    }

    @Test
    fun `FileEnvConfigStore should handle invalid JSON`(testContext: VertxTestContext) {
        // Create invalid JSON file
        val configFile = tempDir.resolve("invalid.json").toFile()
        configFile.writeText("{ invalid json content }")

        val factory = FileEnvConfigStoreFactory()
        val config = JsonObject().put("path", configFile.absolutePath)
        val store = factory.create(vertx, config)

        store
            .get()
            .onComplete(
                testContext.failing { throwable ->
                    testContext.verify {
                        // Should fail due to JSON parsing error
                        assertNotNull(throwable)
                    }
                    testContext.completeNow()
                }
            )
    }

    @Test
    fun `FileEnvConfigStore close should return successful future`(testContext: VertxTestContext) {
        val factory = FileEnvConfigStoreFactory()
        val config = JsonObject().put("path", "test.json")
        val store = factory.create(vertx, config)

        val closeFuture = store.close()
        assertNotNull(closeFuture)

        closeFuture!!.onComplete(
            testContext.succeeding { result ->
                testContext.verify { assertEquals(null, result) }
                testContext.completeNow()
            }
        )
    }

    @Test
    fun `FileEnvConfigStore should integrate with ConfigRetriever`(testContext: VertxTestContext) {
        // Create test config file
        val configFile = tempDir.resolve("integration-config.json").toFile()
        val configContent =
            """
        {
            "app": {
                "name": "test-app",
                "port": "${'$'}{APP_PORT:3000}",
                "debug": "${'$'}{DEBUG_MODE:false}"
            }
        }
        """
                .trimIndent()
        configFile.writeText(configContent)

        System.setProperty("APP_PORT", "4000")
        System.setProperty("DEBUG_MODE", "true")

        val options = ConfigRetrieverOptions().addStore(createEnvFileStore(configFile.absolutePath))

        val retriever = ConfigRetriever.create(vertx, options)

        retriever
            .getConfig()
            .onComplete(
                testContext.succeeding { config ->
                    testContext.verify {
                        val app = config.getJsonObject("app")
                        assertEquals("test-app", app.getString("name"))
                        assertEquals("4000", app.getString("port"))
                        assertEquals("true", app.getString("debug"))
                    }
                    testContext.completeNow()
                }
            )
    }
}
