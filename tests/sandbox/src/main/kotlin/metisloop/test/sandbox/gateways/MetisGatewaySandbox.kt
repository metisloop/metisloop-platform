package metisloop.test.sandbox.gateways

import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely

fun main() = testSafely {
    val dbCredentials = it.startDatabase()

    it.startMetisGateway()

    it.startPersonaService(
        _root_ide_package_.metisloop.test.shared.PERSONA_SERVICE_PORT,
        createDbConfigStore(dbCredentials),
    )

    val gateway = it.createMetisGatewayClient().gateway()

    gateway.createPersona("TEST")
}
