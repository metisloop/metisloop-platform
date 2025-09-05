package metisloop.test.sandbox.services

import metisloop.test.shared.AppTools

fun main() {

    val appTools = AppTools()

    appTools.startPersonaService()

    val service = appTools.createPersonaServiceClient().service()

    service.createPersona("TEST")

    appTools.shutdownAll()
}
