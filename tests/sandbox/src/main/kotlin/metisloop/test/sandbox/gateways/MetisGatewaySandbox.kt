package metisloop.test.sandbox.gateways

import metisloop.gateways.metis.api.Trait
import metisloop.gateways.metis.api.createPersonaRequest
import metisloop.gateways.metis.api.getPersonaRequest
import metisloop.shared.proto.ext.requireSuccess
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely

fun main() = testSafely {
    val dbCredentials = it.startDatabase()

    it.startPersonaService(
        metisloop.test.shared.PERSONA_SERVICE_PORT,
        createDbConfigStore(dbCredentials),
    )

    it.startMetisGateway()

    val gatewayClient = it.createMetisGatewayClient()

    val createResponse =
        gatewayClient.createPersona(
            createPersonaRequest {
                this.name = "TEST"
                this.role = "Test Role"
                this.traits.add(Trait.TRAIT_NOVICE)
                this.traits.add(Trait.TRAIT_CURIOUS)
            }
        )

    createResponse.status.requireSuccess("Create Persona failed")

    val getResponse =
        gatewayClient.getPersona(getPersonaRequest { this.id = createResponse.persona.id })

    getResponse.status.requireSuccess("Get Persona failed")

    println(getResponse)
}
