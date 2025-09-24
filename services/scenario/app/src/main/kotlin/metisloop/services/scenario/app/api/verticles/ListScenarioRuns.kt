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

        val flowRunIds = scenarioRunsDb.map { it.value.flowId!! }.toSet().toList()

        val scenarioFlowRuns =
            flowService.fetchFlowRunsByFlowId(flowRunIds).map {
                val scenarioRun = scenarioRunsDb[it.id]!!

                scenarioRun {
                    this.scenarioId = scenarioId
                    this.personaId = scenarioRun.personaId!!
                    this.id = scenarioRun.scenarioRunId!!
                    this.startedAt = it.createdAt
                    if (it.hasCompletedAt()) {
                        this.completedAt = it.completedAt
                    }
                    this.successful = it.status == FlowRunStatus.FLOW_RUN_STATUS_COMPLETED
                    this.status = asScenarioRunStatus(it.status)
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
