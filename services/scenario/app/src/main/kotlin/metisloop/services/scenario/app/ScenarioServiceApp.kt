package metisloop.services.scenario.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.client.FlowServiceClient
import metisloop.services.scenario.ScenarioConst.Config.APP_CONFIG
import metisloop.services.scenario.app.verticle.CreateScenarioVerticle
import metisloop.services.scenario.app.verticle.RunScenarioVerticle
import metisloop.services.scenario.app.verticle.ScenarioReadVerticle
import metisloop.services.scenario.app.verticle.StreamScenarioVerticle
import metisloop.services.scenario.db.ScenarioDaoFactory
import metisloop.services.scenario.db.ScenarioDbConst
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.db.createDslContext
import metisloop.shared.tools.db.DbMigrator

class ScenarioServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun beforeApp(cfg: JsonObject) {
        val dbSchema = ScenarioDbConst.SCHEMA
        logger.info("Starting migration for schema $dbSchema")
        val jdbcUrl = cfg.getString(SharedConst.Env.JDBC_URL)
        val jdbcUser = cfg.getString(SharedConst.Env.JDBC_USER)
        val jdbcPassword = cfg.getString(SharedConst.Env.JDBC_PASSWORD)
        val dbMigrator = DbMigrator(jdbcUrl, jdbcUser, jdbcPassword, dbSchema)
        dbMigrator.migrate()
        logger.info("Database migration completed for schema $dbSchema")
    }

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val dslContext = createDslContext(cfg, 10)
        val daoFactory = ScenarioDaoFactory(dslContext)

        val flowServiceClient = FlowServiceClient(vertx, cfg)

        builder.apply {
            addWorker { RunScenarioVerticle(daoFactory, flowServiceClient) }
            addWorker { CreateScenarioVerticle(daoFactory, flowServiceClient) }
            addWorker { StreamScenarioVerticle(daoFactory, flowServiceClient) }
            addWorker { RunScenarioVerticle(daoFactory, flowServiceClient) }
            addWorker { ScenarioReadVerticle(daoFactory) }
            addGrpcService(ScenarioService(vertx.eventBus()))
        }
    }
}

fun main() {
    val options: VertxOptions = VertxOptions().setEventLoopPoolSize(5).setWorkerPoolSize(10)
    val adapter = ScenarioServiceApp(options)
    adapter.start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}
