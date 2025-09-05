package metisloop.test.sandbox.services

import metisloop.services.persona.api.Traits
import metisloop.shared.lib.app.createPropertiesConfigStore
import metisloop.test.shared.testSafely

fun main() = testSafely {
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

    service.createPersona("TEST", "test", listOf(Traits.TRAITS_NOVICE))
}
