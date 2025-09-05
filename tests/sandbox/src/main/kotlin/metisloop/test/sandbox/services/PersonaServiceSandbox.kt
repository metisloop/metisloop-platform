package metisloop.test.sandbox.services

import metisloop.shared.lib.app.createPropertiesConfigStore
import metisloop.test.shared.runSafetly

fun main() = runSafetly {
    val dbCredentials = it.startDatabase()

    it.startPersonaService(
        _root_ide_package_.metisloop.test.shared.PERSONA_SERVICE_PORT,
        createPropertiesConfigStore(
            mapOf(
                "JDBC_URL" to dbCredentials.jdbcUrl,
                "JDBC_USER" to dbCredentials.user,
                "JDBC_PASSWORD" to dbCredentials.password,
            )
        ),
    )

    val service = it.createPersonaServiceClient().service()

    service.createPersona("TEST")
}
