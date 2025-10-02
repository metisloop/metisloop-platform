package metisloop.services.flow.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.browseragent.api.client.BrowserAgentServiceClient
import metisloop.services.flow.app.FlowConst.Config.APP_CONFIG
import metisloop.services.flow.app.api.FlowService
import metisloop.services.flow.app.api.verticles.CancelFlowRun
import metisloop.services.flow.app.api.verticles.CreateFlow
import metisloop.services.flow.app.api.verticles.EventHandler
import metisloop.services.flow.app.api.verticles.GetFlow
import metisloop.services.flow.app.api.verticles.GetLastFlowRunEvent
import metisloop.services.flow.app.api.verticles.ListFlowRuns
import metisloop.services.flow.app.api.verticles.ListPendingFlowRunInputs
import metisloop.services.flow.app.api.verticles.StartFlowRun
import metisloop.services.flow.app.api.verticles.StreamFlowRun
import metisloop.services.flow.app.api.verticles.SubmitFlowRunInput
import metisloop.services.flow.db.FlowDaoFactory
import metisloop.services.flow.db.FlowDbConst
import metisloop.services.model.api.client.ModelServiceClient
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.db.createDslContext
import metisloop.shared.lib.model.ModelTemplateResolver
import metisloop.shared.lib.service.ServiceRouter
import metisloop.shared.tools.db.DbMigrator
import metisloop.workflow.flows.shared.FlowRegistry
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.interviewsession.InterviewSessionFlowBuilder
import metisloop.workflows.flows.interviewsession.InterviewSessionFlowDomain
import metisloop.workflows.flows.scenariorunner.ScenarioRunnerFlowBuilder
import metisloop.workflows.flows.scenariorunner.ScenarioRunnerFlowDomain

class FlowServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun beforeApp(cfg: JsonObject) {
        DbMigrator.of(cfg, FlowDbConst.SCHEMA).migrate()
    }

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val dslContext = createDslContext(cfg, 10)
        val daoFactory = FlowDaoFactory(dslContext)

        val modelServiceClient = registerClient { ModelServiceClient(vertx, cfg) }
        val browserAgentServiceClient = registerClient { BrowserAgentServiceClient(vertx, cfg) }

        // Create ModelTemplateResolver with fallback to classpath
        val modelTemplateResolver = ModelTemplateResolver(cfg, "workflow/flows/scenario-runner-v1")

        val nodeContext =
            NodeContext(modelServiceClient, browserAgentServiceClient, modelTemplateResolver)
        val flowRegistry =
            FlowRegistry().apply {
                register(ScenarioRunnerFlowBuilder(nodeContext), ScenarioRunnerFlowDomain())
                register(InterviewSessionFlowBuilder(nodeContext), InterviewSessionFlowDomain())
            }

        val flowContext = FlowContext(modelServiceClient, flowRegistry, daoFactory)

        builder.apply {
            addWorker { CreateFlow(flowContext) }
            addWorker { GetFlow(flowContext) }
            addWorker { ListFlowRuns(flowContext) }
            addWorker { StartFlowRun(flowContext) }
            addWorker { CancelFlowRun(flowContext) }
            addWorker { SubmitFlowRunInput(flowContext) }
            addWorker { GetLastFlowRunEvent(flowContext) }
            addWorker { EventHandler(flowContext) }
            addWorker { StreamFlowRun(flowRegistry, flowContext) }
            addWorker { ListPendingFlowRunInputs(flowContext) }

            val serviceRouter = ServiceRouter(vertx)
            addGrpcService(FlowService(serviceRouter))
        }
    }
}

fun main() {
    FlowServiceApp().start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}

data class FlowContext(
    val modelServiceClient: ModelServiceClient,
    val flowRegistry: FlowRegistry,
    val daoFactory: FlowDaoFactory,
)
