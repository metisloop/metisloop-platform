package metisloop.test.shared

import metisloop.shared.lib.app.createPropertiesConfigStore

fun testSafely(block: (TestHarness) -> Unit) {
    TestHarness().use { harness -> block(harness) }
}

fun createDbConfigStore(dbCredentials: TestHarness.DatabaseCredentials) =
    createPropertiesConfigStore(
        mapOf(
            "JDBC_URL" to dbCredentials.jdbcUrl,
            "JDBC_USER" to dbCredentials.user,
            "JDBC_PASSWORD" to dbCredentials.password,
        )
    )
