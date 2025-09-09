package metisloop.services.flow.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.flow.FlowConst.Config.APP_CONFIG
import metisloop.services.model.api.client.ModelServiceClient
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.workflow.flows.shared.FlowRegistry
import metisloop.workflow.flows.shared.FlowServices
import metisloop.workflows.flows.scenariorunner.ScenarioRunnerBuilder
import metisloop.workflows.flows.scenariorunner.ScenarioRunnerDomain
import metisloop.workflows.flows.scenariosteps.ScenarioStepsBuilder
import metisloop.workflows.flows.scenariosteps.ScenarioStepsDomain

class FlowServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {

        val modelServiceClient = ModelServiceClient(vertx, cfg)
        val flowService = FlowServices(modelServiceClient)
        val flowRegistry =
            FlowRegistry().apply {
                register(ScenarioRunnerBuilder(flowService), ScenarioRunnerDomain())
                register(ScenarioStepsBuilder(flowService), ScenarioStepsDomain())
            }

        builder.apply {
            addWorker { FlowCommandVerticle(flowRegistry) }
            addWorker { FlowEventsVerticle(flowRegistry) }
            addGrpcService(FlowService(vertx.eventBus()))
        }
    }
}

fun main() {
    val options: VertxOptions = VertxOptions().setEventLoopPoolSize(5).setWorkerPoolSize(10)
    val application = FlowServiceApp(options)
    application.start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}
