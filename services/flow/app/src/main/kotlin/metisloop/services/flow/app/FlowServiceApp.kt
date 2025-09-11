package metisloop.services.flow.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.flow.FlowConst.Config.APP_CONFIG
import metisloop.services.flow.app.api.FlowService
import metisloop.services.flow.app.api.verticles.CancelFlowRunVerticle
import metisloop.services.flow.app.api.verticles.ControllerEventHandlerVerticle
import metisloop.services.flow.app.api.verticles.CreateFlowVerticle
import metisloop.services.flow.app.api.verticles.GetFlowVerticle
import metisloop.services.flow.app.api.verticles.ListFlowRunsVerticle
import metisloop.services.flow.app.api.verticles.StartFlowRunVerticle
import metisloop.services.flow.app.api.verticles.StreamFlowRunVerticle
import metisloop.services.flow.app.api.verticles.SubmitFlowRunInputVerticle
import metisloop.services.flow.db.FlowDaoFactory
import metisloop.services.flow.db.FlowDbConst
import metisloop.services.model.api.client.ModelServiceClient
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.db.createDslContext
import metisloop.shared.tools.db.DbMigrator
import metisloop.workflow.flows.shared.FlowRegistry
import metisloop.workflow.flows.shared.NodeConext
import metisloop.workflows.flows.scenariorunner.ScenarioRunnerBuilder
import metisloop.workflows.flows.scenariorunner.ScenarioRunnerDomain
import metisloop.workflows.flows.scenariosteps.ScenarioStepsBuilder
import metisloop.workflows.flows.scenariosteps.ScenarioStepsDomain

class FlowServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun beforeApp(cfg: JsonObject) {
        DbMigrator.of(cfg, FlowDbConst.SCHEMA).migrate()
    }

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val dslContext = createDslContext(cfg, 10)
        val daoFactory = FlowDaoFactory(dslContext)

        val modelServiceClient = registerClient { ModelServiceClient(vertx, cfg) }
        val nodeContext = NodeConext(modelServiceClient)
        val flowRegistry =
            FlowRegistry().apply {
                register(ScenarioRunnerBuilder(nodeContext), ScenarioRunnerDomain())
                register(ScenarioStepsBuilder(nodeContext), ScenarioStepsDomain())
            }

        val flowContext = FlowContext(modelServiceClient, flowRegistry, daoFactory)

        builder.apply {
            addWorker { CreateFlowVerticle(flowContext) }
            addWorker { GetFlowVerticle(flowContext) }
            addWorker { ListFlowRunsVerticle(flowContext) }
            addWorker { StartFlowRunVerticle(flowContext) }
            addWorker { CancelFlowRunVerticle(flowContext) }
            addWorker { SubmitFlowRunInputVerticle(flowContext) }
            addWorker { ControllerEventHandlerVerticle(flowContext) }
            addWorker { StreamFlowRunVerticle(flowRegistry, flowContext) }
            addGrpcService(FlowService(vertx.eventBus()))
        }
    }
}

fun main() {
    val options: VertxOptions = VertxOptions().setEventLoopPoolSize(5).setWorkerPoolSize(10)
    val application = FlowServiceApp(options)
    application.start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}

data class FlowContext(
    val modelServiceClient: ModelServiceClient,
    val flowRegistry: FlowRegistry,
    val daoFactory: FlowDaoFactory,
)
