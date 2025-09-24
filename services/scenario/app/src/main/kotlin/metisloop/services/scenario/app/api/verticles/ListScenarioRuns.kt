package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.FlowRun.FlowRunStatus
import metisloop.services.scenario.api.ListScenarioRunsRequest
import metisloop.services.scenario.api.listScenarioRunsResponse
import metisloop.services.scenario.api.scenarioRun
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.app.api.ScenarioMapper.asScenarioRunStatus
import metisloop.shared.lib.ext.notFoundStatus
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.ext.validationFailedStatus
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class ListScenarioRuns(context: ScenarioContext) : BaseVerticle() {

    private val scenarioDao = context.daoFactory.createScenarioDao()
    private val scenarioRunsDao = context.daoFactory.createScenarioRunsDao()
    private val flowService = context.flowServiceClient.service()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(ScenarioConst.VerticleAddress.LIST_SCENARIO_RUNS_ADDRESS)
    }

    @MessageHandler
    suspend fun onListScenarioRunsRequest(message: Message<ListScenarioRunsRequest>) {
        val request = message.body()
        logInfo("Received request to list scenario runs: $request")

        if (!request.hasFilter()) {
            return message.reply(
                listScenarioRunsResponse { this.status = validationFailedStatus() }
            )
        }

        val filter = request.filter

        val scenarioId = filter.scenarioId
        scenarioDao.findByScenarioId(scenarioId)
            ?: return message.reply(listScenarioRunsResponse { this.status = notFoundStatus() })

        val scenarioRunsDb =
            scenarioRunsDao.findByScenarioId(scenarioId).associateBy { it.flowRunId }

        val flowRuns = flowService.fetchFlowRunsByRef(scenarioId)

        val scenarioFlowRuns =
            flowRuns.map { flowRun ->
                val scenarioRun = scenarioRunsDb[flowRun.id]
                scenarioRun {
                    this.scenarioId = scenarioId
                    this.personaId = scenarioRun?.personaId ?: ""
                    this.id = scenarioRun?.scenarioRunId ?: flowRun.id
                    this.startedAt = flowRun.createdAt
                    if (flowRun.hasCompletedAt()) {
                        this.completedAt = flowRun.completedAt
                    }
                    this.successful = flowRun.status == FlowRunStatus.FLOW_RUN_STATUS_COMPLETED
                    this.status = asScenarioRunStatus(flowRun.status)
                }
            }
        message.reply(
            listScenarioRunsResponse {
                this.status = successStatus()
                this.scenarioRuns.addAll(scenarioFlowRuns)
            }
        )
    }
}
