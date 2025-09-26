package metisloop.test.sandbox.gateways

import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import metisloop.gateways.metis.api.CreateScenarioRequestKt.objective
import metisloop.gateways.metis.api.ScenarioType
import metisloop.gateways.metis.api.attribute
import metisloop.gateways.metis.api.createPersonaRequest
import metisloop.gateways.metis.api.createScenarioRequest
import metisloop.gateways.metis.api.personaWeight
import metisloop.gateways.metis.api.runScenarioRequest
import metisloop.gateways.metis.api.streamScenarioRunRequest
import metisloop.shared.lib.ext.requireSuccess
import metisloop.test.shared.testSafely

fun main() = testSafely { harness ->
    val gatewayClient =
        harness.createMetisGatewayClient("platform-dev.metisloop.com", 443).withUserId("ABC123")

    val pResponse =
        gatewayClient.createPersona(
            createPersonaRequest {
                this.orgId = "123"
                this.name = "Test Persona"
                this.description = "CTO persona for testing"
                this.weights.add(
                    personaWeight {
                        this.name = "confidence"
                        this.description = "Confidence level"
                        this.weight = 75
                    }
                )
                this.attributes.add(
                    attribute {
                        this.attribute = "curious"
                        this.weight = 85
                    }
                )
            }
        )

    pResponse.status.requireSuccess("Failed to create persona")

    val personaId = pResponse.persona.id

    val csResponse =
        gatewayClient.createScenario(
            createScenarioRequest {
                this.orgId = "123"
                this.name = "Navigate Wikipedia"
                this.initialUrl = "https://www.wikipedia.org/"
                this.scenarioType = ScenarioType.SCENARIO_TYPE_EXPLORATORY
                this.description = "Navigate the Wikipedia site"
                this.objectives.add(
                    objective {
                        this.goal = "Find an article on the current president of America"
                        this.assertion = "An article was displayed for Donald Trump"
                    }
                )
            }
        )

    csResponse.status.requireSuccess("Failed to create scenario")

    val rsResult =
        gatewayClient.runScenario(
            runScenarioRequest {
                this.scenarioId = csResponse.id
                this.personaId = personaId
            }
        )

    csResponse.status.requireSuccess("Failed to run scenario")

    runBlocking {
        withTimeout(5.minutes) {
            withContext(Dispatchers.IO) {
                val eventIterator =
                    gatewayClient.streamScenarioRun(
                        streamScenarioRunRequest { this.runId = rsResult.id }
                    )

                for (event in eventIterator) {
                    println(event)
                }
            }
        }
    }
}
