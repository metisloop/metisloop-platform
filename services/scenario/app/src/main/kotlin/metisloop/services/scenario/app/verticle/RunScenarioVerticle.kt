package metisloop.services.scenario.app.verticle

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
    private val scenarioRunDao = daoFactory.createScenarioRunsDao()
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

        val scenario =
            scenarioDao.findByScenarioId(request.scenarioId)
                ?: return message.reply(
                    runScenarioResponse {
                        this.status = failStatus(StatusErrors.NOT_FOUND_STATUS_ERROR)
                    }
                )

        logInfo(
            "Found scenario ${scenario.name} for id ${scenario.scenarioId} with flowId: ${scenario.flowId}"
        )
        val scenarioRunId = createUUID()

        val flowRunId = flowService.runFlow(scenario.flowId!!)

        scenarioRunDao.insert(scenario.scenarioId!!, scenarioRunId, flowRunId)
        logInfo("Inserted new scenario run with id $scenarioRunId linked to flowRunId: $flowRunId")

        message.reply(
            runScenarioResponse {
                this.status = successStatus()
                this.id = scenarioRunId
            }
        )
    }

    private fun validateRunScenarioRequest(request: RunScenarioRequest): String? {
        if (request.scenarioId.isBlank()) {
            return "Scenario ID cannot be empty"
        }
        return null
    }
}
