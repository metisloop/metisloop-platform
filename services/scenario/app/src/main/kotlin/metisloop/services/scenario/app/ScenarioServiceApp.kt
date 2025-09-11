package metisloop.services.scenario.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.client.FlowServiceClient
import metisloop.services.persona.api.PersonaServiceClient
import metisloop.services.scenario.app.ScenarioConst.Config.APP_CONFIG
import metisloop.services.scenario.app.api.ScenarioService
import metisloop.services.scenario.app.api.verticles.CreateScenario
import metisloop.services.scenario.app.api.verticles.ListScenarioRuns
import metisloop.services.scenario.app.api.verticles.ListScenarios
import metisloop.services.scenario.app.api.verticles.RunScenario
import metisloop.services.scenario.app.api.verticles.StreamScenario
import metisloop.services.scenario.db.ScenarioDaoFactory
import metisloop.services.scenario.db.ScenarioDbConst
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.db.createDslContext
import metisloop.shared.tools.db.DbMigrator

class ScenarioServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun beforeApp(cfg: JsonObject) {
        DbMigrator.of(cfg, ScenarioDbConst.SCHEMA).migrate()
    }

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val dslContext = createDslContext(cfg, 10)
        val daoFactory = ScenarioDaoFactory(dslContext)

        val flowServiceClient = registerClient { FlowServiceClient(vertx, cfg) }
        val personaServiceClient = registerClient { PersonaServiceClient(vertx, cfg) }
        val scenarioContext = ScenarioContext(flowServiceClient, personaServiceClient, daoFactory)

        builder.apply {
            addWorker { RunScenario(scenarioContext) }
            addWorker { CreateScenario(scenarioContext) }
            addWorker { StreamScenario(scenarioContext) }
            addWorker { RunScenario(scenarioContext) }
            addWorker { ListScenarioRuns(scenarioContext) }
            addWorker { ListScenarios(scenarioContext) }
            addGrpcService(ScenarioService(vertx.eventBus()))
        }
    }
}

fun main() {
    val options: VertxOptions = VertxOptions().setEventLoopPoolSize(5).setWorkerPoolSize(10)
    val adapter = ScenarioServiceApp(options)
    adapter.start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}

data class ScenarioContext(
    val flowServiceClient: FlowServiceClient,
    val personaServiceClient: PersonaServiceClient,
    val daoFactory: ScenarioDaoFactory,
)
