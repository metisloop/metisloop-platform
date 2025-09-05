package metisloop.test.sandbox.gateways

import metisloop.test.shared.testSafely

fun main() = testSafely {
    it.startMetisGateway()

    val gateway = it.createMetisGatewayClient().gateway()

    gateway.createPersona("TEST")
}
