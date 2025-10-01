package metisloop.test.sandbox.gateways

import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import metisloop.gateways.metis.api.persona.attribute
import metisloop.gateways.metis.api.persona.createPersonaRequest
import metisloop.gateways.metis.api.persona.personaWeight
import metisloop.gateways.metis.api.scenario.CreateScenarioRequestKt.objective
import metisloop.gateways.metis.api.scenario.ScenarioType
import metisloop.gateways.metis.api.scenario.createScenarioRequest
import metisloop.gateways.metis.api.scenario.runScenarioRequest
import metisloop.gateways.metis.api.scenario.streamScenarioRunRequest
import metisloop.shared.lib.ext.requireSuccess
import metisloop.test.shared.testSafely

fun main() = testSafely { harness ->
    val gatewayClient =
        harness.createMetisGatewayClient("platform-dev.metisloop.com", 443).withUserId("ABC123")

    val pResponse =
        gatewayClient
            .persona()
            .createPersona(
                createPersonaRequest {
                    this.orgId = "123"
                    this.name = "Distracted User"
                    this.description =
                        "User with extremely short attention span who gets easily distracted by shopping, ads, and entertainment content. Abandons original tasks when something more interesting appears."
                    this.weights.add(
                        personaWeight {
                            this.name = "attention_span"
                            this.description =
                                "Ability to focus on tasks without getting distracted"
                            this.weight = 15
                        }
                    )
                    this.weights.add(
                        personaWeight {
                            this.name = "impulsivity"
                            this.description = "Tendency to make quick decisions without thinking"
                            this.weight = 95
                        }
                    )
                    this.weights.add(
                        personaWeight {
                            this.name = "shopping_attraction"
                            this.description = "Irresistible draw to shopping content and deals"
                            this.weight = 90
                        }
                    )
                    this.weights.add(
                        personaWeight {
                            this.name = "task_persistence"
                            this.description = "Ability to stick with original goals and tasks"
                            this.weight = 10
                        }
                    )
                    this.attributes.add(
                        attribute {
                            this.attribute = "easily_bored"
                            this.weight = 95
                        }
                    )
                    this.attributes.add(
                        attribute {
                            this.attribute = "ad_susceptible"
                            this.weight = 90
                        }
                    )
                    this.attributes.add(
                        attribute {
                            this.attribute = "impulsive_shopper"
                            this.weight = 95
                        }
                    )
                    this.attributes.add(
                        attribute {
                            this.attribute = "entertainment_seeking"
                            this.weight = 85
                        }
                    )
                    this.attributes.add(
                        attribute {
                            this.attribute = "task_abandoner"
                            this.weight = 90
                        }
                    )
                }
            )

    pResponse.status.requireSuccess("Failed to create persona")

    val personaId = pResponse.persona.id

    val csResponse =
        gatewayClient
            .scenario()
            .createScenario(
                createScenarioRequest {
                    this.orgId = "123"
                    this.name = "Complete Form Task"
                    this.initialUrl = "https://metis-test-harness.vercel.app/harness/form"
                    this.scenarioType = ScenarioType.SCENARIO_TYPE_DISCOVERY
                    this.description = "Complete a form with specific information"
                    this.objectives.add(
                        objective {
                            this.goal =
                                "Complete the form. You should use full name: Ian Brennan, email: ian@metisloop.com, message: Hello World!. The form should show a success message at the end."
                            this.assertion =
                                "Form was successfully submitted with the specified information and a success message was displayed"
                        }
                    )
                }
            )

    csResponse.status.requireSuccess("Failed to create scenario")

    val rsResult =
        gatewayClient
            .scenario()
            .runScenario(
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
                    gatewayClient
                        .scenario()
                        .streamScenarioRun(streamScenarioRunRequest { this.runId = rsResult.id })

                for (event in eventIterator) {
                    println(event)
                }
            }
        }
    }
}
