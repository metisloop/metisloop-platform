package metisloop.gateways.metis.app.api.scenario

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.scenario.PreviewObjectivesRequest
import metisloop.gateways.metis.api.scenario.previewObjectivesResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisContext
import metisloop.services.scenario.api.previewObjectivesRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class PreviewObjectivesGateway(context: MetisContext) : BaseVerticle() {

    private val scenarioClient = context.scenarioServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(MetisConst.ScenarioAddress.PREVIEW_OBJECTIVES_ADDRESS)
    }

    @MessageHandler
    suspend fun onPreviewObjectivesRequest(message: Message<PreviewObjectivesRequest>) {
        val request = message.body()
        logInfo("Received request to preview objectives for scenario: ${request.scenarioName}")

        val response =
            scenarioClient.previewObjectives(
                message.headers(),
                previewObjectivesRequest {
                    this.scenarioName = request.scenarioName
                    this.scenarioDescription = request.scenarioDescription
                },
            )

        message.reply(
            previewObjectivesResponse {
                this.status = response.status
                this.objectives.addAll(
                    response.objectivesList.map { serviceObjective ->
                        metisloop.gateways.metis.api.scenario.PreviewObjectivesResponse
                            .PreviewObjective
                            .newBuilder()
                            .setGoal(serviceObjective.goal)
                            .setAssertion(serviceObjective.assertion)
                            .build()
                    }
                )
            }
        )
    }
}
