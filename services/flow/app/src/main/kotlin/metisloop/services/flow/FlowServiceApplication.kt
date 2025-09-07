package metisloop.services.flow

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.flow.WorkflowConst.Config.APP_CONFIG
import metisloop.services.flow.api.FlowCommandVerticle
import metisloop.services.flow.api.FlowEventsVerticle
import metisloop.services.flow.api.FlowService
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.workflow.flows.shared.FlowRegistry
import metisloop.workflows.flows.scenariosimulation.ScenarioSimulationBuilder
import metisloop.workflows.flows.scenariosimulation.ScenarioSimulationDomain

class FlowServiceApplication(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {

        val flowRegistry =
            FlowRegistry().apply {
                register(ScenarioSimulationBuilder(), ScenarioSimulationDomain())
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
    val application = FlowServiceApplication(options)
    application.start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}
