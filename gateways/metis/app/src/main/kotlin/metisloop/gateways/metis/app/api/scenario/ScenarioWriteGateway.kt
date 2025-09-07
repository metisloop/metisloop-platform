package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.MetisConst
import metisloop.gateways.metis.api.CreateScenarioRequest
import metisloop.gateways.metis.api.RunScenarioRequest
import metisloop.gateways.metis.api.createScenarioResponse
import metisloop.gateways.metis.api.runScenarioResponse
import metisloop.services.scenario.api.ScenarioServiceClient
import metisloop.services.scenario.api.createScenarioRequest
import metisloop.services.scenario.api.runScenarioRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ScenarioWriteGateway(private val scenarioClient: ScenarioServiceClient) : BaseVerticle() {

    override fun resolveAddress(config: JsonObject): String {
        return MetisConst.VerticleAddress.WRITE_SCENARIO_ADDRESS
    }

    @MessageHandler
    fun onCreateScenarioRequest(message: Message<CreateScenarioRequest>) {
        val request = message.body()
        logInfo("Received request to create scenario: $request")

        val response =
            scenarioClient.createScenario(
                createScenarioRequest {
                    this.name = request.name
                    this.description = request.description
                    this.personaId = request.personaId
                    this.initialUrl = request.initialUrl
                    this.objectives.addAll(request.objectivesList.map { asServiceObjective(it) })
                }
            )

        message.reply(
            createScenarioResponse {
                this.status = response.status
                this.id = response.id
            }
        )
    }

    @MessageHandler
    fun onRunScenarioRequest(message: Message<RunScenarioRequest>) {
        val request = message.body()
        logInfo("Received request to run scenario: $request")

        val response =
            scenarioClient.runScenario(runScenarioRequest { this.scenarioId = request.scenarioId })

        message.reply(
            runScenarioResponse {
                this.status = response.status
                this.id = response.id
            }
        )
    }
}
