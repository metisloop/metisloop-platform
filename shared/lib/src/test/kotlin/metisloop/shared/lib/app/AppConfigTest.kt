package metisloop.shared.lib.app

import io.vertx.config.ConfigRetriever
import io.vertx.config.ConfigRetrieverOptions
import io.vertx.core.Vertx
import io.vertx.junit5.VertxExtension
import io.vertx.junit5.VertxTestContext
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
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
        tempDir.toFile().deleteRecursively()
        System.clearProperty("BROWSERUSE_SERVICE_PORT")
        System.clearProperty("TEST_STRING_VAR")
        vertx.close().onComplete(testContext.succeedingThenComplete())
    }

    @Test
    fun `FileEnvConfigStore should convert numeric interpolated values to integers`(
        testContext: VertxTestContext
    ) {
        val configFile = tempDir.resolve("numeric-test.json").toFile()
        val configContent =
            """
        {
            "services": {
                "browser_use": {
                    "host": "localhost",
                    "port": "${'$'}{BROWSERUSE_SERVICE_PORT:8110}"
                }
            }
        }
        """
                .trimIndent()
        configFile.writeText(configContent)

        // Set port as string (as environment variables always are)
        System.setProperty("BROWSERUSE_SERVICE_PORT", "443")

        val options = ConfigRetrieverOptions().addStore(createEnvFileStore(configFile.absolutePath))
        val retriever = ConfigRetriever.create(vertx, options)

        retriever
            .getConfig()
            .onComplete(
                testContext.succeeding { config ->
                    testContext.verify {
                        val browserUse =
                            config.getJsonObject("services").getJsonObject("browser_use")

                        // This should work now - port should be an integer, not a string
                        val port = browserUse.getInteger("port")
                        assertEquals(443, port)

                        // Host should still be a string
                        assertEquals("localhost", browserUse.getString("host"))
                    }
                    testContext.completeNow()
                }
            )
    }

    @Test
    fun `FileEnvConfigStore should keep string values as strings when not numeric`(
        testContext: VertxTestContext
    ) {
        val configFile = tempDir.resolve("string-test.json").toFile()
        val configContent =
            """
        {
            "api": {
                "url": "${'$'}{TEST_STRING_VAR:https://default.com}",
                "timeout": "${'$'}{API_TIMEOUT:30}"
            }
        }
        """
                .trimIndent()
        configFile.writeText(configContent)

        System.setProperty("TEST_STRING_VAR", "https://example.com")

        val options = ConfigRetrieverOptions().addStore(createEnvFileStore(configFile.absolutePath))
        val retriever = ConfigRetriever.create(vertx, options)

        retriever
            .getConfig()
            .onComplete(
                testContext.succeeding { config ->
                    testContext.verify {
                        val api = config.getJsonObject("api")

                        // URL should be string (non-numeric default)
                        assertEquals("https://example.com", api.getString("url"))

                        // Timeout should be integer (numeric default)
                        assertEquals(30, api.getInteger("timeout"))
                    }
                    testContext.completeNow()
                }
            )
    }
}
