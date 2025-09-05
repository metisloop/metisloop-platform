package metisloop.test.sandbox.services

import metisloop.services.persona.api.Trait
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely

fun main() = testSafely {
    val dbCredentials = it.startDatabase()

    it.startPersonaService(
        metisloop.test.shared.PERSONA_SERVICE_PORT,
        createDbConfigStore(dbCredentials),
    )

    val service = it.createPersonaServiceClient().service()

    service.createPersona("TEST", "test", listOf(Trait.TRAIT_NOVICE))
}
