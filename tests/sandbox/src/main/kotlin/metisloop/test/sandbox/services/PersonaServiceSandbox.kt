package metisloop.test.sandbox.services

import metisloop.test.shared.IntegrationComponents

fun main() {

    val components = IntegrationComponents()

    components.startPersonaService()

    val service = components.createPersonaServiceClient().service()

    service.createPersona("TEST")

    components.shutdownAll()
}
