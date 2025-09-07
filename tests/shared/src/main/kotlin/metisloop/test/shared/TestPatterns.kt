package metisloop.test.shared

import kotlinx.coroutines.runBlocking
import metisloop.shared.lib.app.createPropertiesConfigStore

fun testSafely(block: suspend (TestHarness) -> Unit) {
    runBlocking { TestHarness().use { harness -> block(harness) } }
}

fun createDbConfigStore(dbCredentials: TestHarness.DatabaseCredentials) =
    createPropertiesConfigStore(
        mapOf(
            "JDBC_URL" to dbCredentials.jdbcUrl,
            "JDBC_USER" to dbCredentials.user,
            "JDBC_PASSWORD" to dbCredentials.password,
        )
    )
