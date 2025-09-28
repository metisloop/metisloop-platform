package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.scenario.api.GetScenarioRunRequest
import metisloop.services.scenario.api.getScenarioRunResponse
import metisloop.services.scenario.api.scenarioRun
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.app.api.ScenarioMapper.asScenarioRunStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GetScenarioRun(context: ScenarioContext) : BaseVerticle() {

    private val scenarioRunsDao = context.daoFactory.createScenarioRunsDao()
    private val flowService = context.flowServiceClient.service()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(ScenarioConst.VerticleAddress.GET_SCENARIO_RUN_ADDRESS)
    }

    @MessageHandler
    suspend fun onGetScenarioRunRequest(message: Message<GetScenarioRunRequest>) {

        val request = message.body()
        logInfo("Received request to get scenario run: $request")

        val scenarioRunId = request.scenarioRunId
        if (scenarioRunId.isBlank()) {
            throw ValidationException("Scenario run id is missing")
        }

        val scenarioRunDb =
            scenarioRunsDao.findByScenarioRunId(scenarioRunId)
                ?: throw NotFoundException("Scenario run id is invalid")

        logInfo(
            "Found scenario run id: ${scenarioRunDb.scenarioRunId} with flow run ID: ${scenarioRunDb.flowRunId}"
        )

        val flowRunId = scenarioRunDb.flowRunId!!

        logInfo("Fetching flow run with ID: $flowRunId")
        val flowRun =
            flowService.fetchFlowRunById(flowRunId)
                ?: throw NotFoundException("Flow run id is invalid")

        logInfo("Found flow run: ${flowRun.id} with status: ${flowRun.status}")

        val scenarioRunProto = scenarioRun {
            this.id = scenarioRunDb.scenarioRunId ?: ""
            this.scenarioId = scenarioRunDb.scenarioId ?: ""
            this.personaId = scenarioRunDb.personaId ?: ""
            this.initialUrl = "" // Not stored in scenario runs, would need to fetch from scenario
            this.startedAt = flowRun.createdAt
            if (flowRun.hasCompletedAt()) {
                this.completedAt = flowRun.completedAt
            }
            this.successful =
                flowRun.status ==
                    metisloop.services.flow.api.FlowRun.FlowRunStatus.FLOW_RUN_STATUS_COMPLETED
            this.status = asScenarioRunStatus(flowRun.status)
        }

        logInfo("Successfully created scenario run response")
        message.reply(
            getScenarioRunResponse {
                this.status = successStatus()
                this.scenarioRun = scenarioRunProto
            }
        )
    }
}
