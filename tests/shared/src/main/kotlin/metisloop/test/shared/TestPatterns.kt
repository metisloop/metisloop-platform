package metisloop.test.shared

import kotlinx.coroutines.runBlocking
import metisloop.shared.lib.app.createPropertiesConfigStore

fun testSafely(block: suspend (TestHarness) -> Unit) {
    runBlocking { TestHarness().use { harness -> block(harness) } }
}

fun createDbConfigStore(
    dbCredentials: TestHarness.DatabaseCredentials
): io.vertx.config.ConfigStoreOptions {

    return createPropertiesConfigStore(
        mapOf(
            "DB_HOST" to dbCredentials.host,
            "DB_PORT" to dbCredentials.port,
            "DB_NAME" to dbCredentials.dbName,
            "DB_USER" to dbCredentials.user,
            "DB_PASSWORD" to dbCredentials.password,
        )
    )
}
