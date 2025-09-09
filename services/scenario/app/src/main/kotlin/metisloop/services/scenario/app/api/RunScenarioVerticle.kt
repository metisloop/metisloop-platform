package metisloop.services.scenario.app.api

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.client.FlowServiceClient
import metisloop.services.scenario.ScenarioConst
import metisloop.services.scenario.api.RunScenarioRequest
import metisloop.services.scenario.api.runScenarioResponse
import metisloop.services.scenario.db.ScenarioDaoFactory
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.ext.successStatus
import metisloop.shared.proto.status.StatusErrors

@Suppress("unused")
class RunScenarioVerticle(daoFactory: ScenarioDaoFactory, flowServiceClient: FlowServiceClient) :
    BaseVerticle() {

    private val scenarioDao = daoFactory.createScenarioDao()
    private val objectiveDao = daoFactory.createObjectiveDao()
    private val transactionManager = daoFactory.createTransactionManager()

    private val flowService = flowServiceClient.service()

    override fun resolveAddress(config: JsonObject): String {
        return ScenarioConst.VerticleAddress.RUN_SCENARIO_ADDRESS
    }

    @MessageHandler
    fun onRunScenarioRequest(message: Message<RunScenarioRequest>) {
        val request = message.body()
        logInfo("Received request to run scenario: $request")

        val validationError = validateRunScenarioRequest(request)
        if (validationError != null) {
            logError("Validation failed: $validationError")
            return message.reply(
                runScenarioResponse {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        try {
            // 1. Verify the scenario exists
            val scenario = scenarioDao.findByScenarioId(request.scenarioId)
            if (scenario == null) {
                return message.reply(
                    runScenarioResponse {
                        this.status = failStatus(StatusErrors.NOT_FOUND_STATUS_ERROR)
                    }
                )
            }

            // 2. Create a new run record
            // TODO: Trigger scenario run via flow service instead of persisting
            val runId = createUUID()

            // TODO: 3. Queue the scenario for execution (possibly via flow service)

            message.reply(
                runScenarioResponse {
                    this.status = successStatus()
                    this.id = runId
                }
            )
        } catch (e: Exception) {
            logError("Error running scenario", e)
            message.reply(
                runScenarioResponse {
                    this.status = failStatus(StatusErrors.INTERNAL_ERROR_STATUS_ERROR)
                }
            )
        }
    }

    private fun validateRunScenarioRequest(request: RunScenarioRequest): String? {
        if (request.scenarioId.isBlank()) {
            return "Scenario ID cannot be empty"
        }
        return null
    }
}
