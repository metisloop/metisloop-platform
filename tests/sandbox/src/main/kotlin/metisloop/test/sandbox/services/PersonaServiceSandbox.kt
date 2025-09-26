package metisloop.test.sandbox.services

import io.vertx.core.MultiMap
import metisloop.services.persona.api.attribute
import metisloop.services.persona.api.createPersonaRequest
import metisloop.services.persona.api.personaWeight
import metisloop.shared.lib.SharedConst
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely

fun main() = testSafely {
    val dbCredentials = it.startDatabase()

    it.startPersonaService(
        metisloop.test.shared.PERSONA_SERVICE_PORT,
        createDbConfigStore(dbCredentials),
    )

    val service = it.createPersonaServiceClient()

    val busHeaders = MultiMap.caseInsensitiveMultiMap()
    busHeaders.set(SharedConst.BusHeader.USER_ID, "test-user-id")

    service.createPersona(
        busHeaders,
        createPersonaRequest {
            this.orgId = "TEST"
            this.name = "test"
            this.description = "Test persona"
            this.weights.add(
                personaWeight {
                    this.name = "novice_level"
                    this.description = "Level of experience"
                    this.weight = 30
                }
            )
            this.attributes.add(
                attribute {
                    this.attribute = "novice"
                    this.weight = 80
                }
            )
        },
    )
}
