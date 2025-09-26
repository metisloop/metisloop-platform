package metisloop.test.sandbox.services

import io.vertx.core.MultiMap
import kotlinx.coroutines.delay
import metisloop.services.persona.api.Trait
import metisloop.shared.lib.SharedConst
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely

fun main() = testSafely {
    val dbCredentials = it.startDatabase()

    it.startPersonaService(
        metisloop.test.shared.PERSONA_SERVICE_PORT,
        createDbConfigStore(dbCredentials),
    )

    delay(60_000)

    val service = it.createPersonaServiceClient().service()

    val busHeaders = MultiMap.caseInsensitiveMultiMap()
    busHeaders.set(SharedConst.BusHeader.USER_ID, "test-user-id")

    service.createPersona(busHeaders, "TEST", "test", listOf(Trait.TRAIT_NOVICE))
}
