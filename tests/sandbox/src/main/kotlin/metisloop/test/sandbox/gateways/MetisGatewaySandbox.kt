package metisloop.test.sandbox.gateways

import metisloop.test.shared.runSafetly

fun main() = runSafetly {
    it.startMetisGateway()

    val gateway = it.createMetisGatewayClient().gateway()

    gateway.createPersona("TEST")
}
