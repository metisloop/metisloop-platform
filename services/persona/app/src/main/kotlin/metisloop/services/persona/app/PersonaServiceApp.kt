package metisloop.services.persona.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.persona.PersonaConst.Config.APP_CONFIG
import metisloop.services.persona.app.api.PersonaReadVerticle
import metisloop.services.persona.app.api.PersonaService
import metisloop.services.persona.app.api.PersonaWriteVerticle
import metisloop.services.persona.app.db.PersonaDaoFactory
import metisloop.services.persona.db.PersonaDbConst
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.db.createDslContext
import metisloop.shared.tools.db.DbMigrator

class PersonaServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun beforeApp(cfg: JsonObject) {
        val dbSchema = PersonaDbConst.SCHEMA
        logger.info("Starting migration completed for schema $dbSchema")
        val jdbcUrl = cfg.getString(SharedConst.Env.JDBC_URL)
        val jdbcUser = cfg.getString(SharedConst.Env.JDBC_USER)
        val jdbcPassword = cfg.getString(SharedConst.Env.JDBC_PASSWORD)
        val dbMigrator = DbMigrator(jdbcUrl, jdbcUser, jdbcPassword, dbSchema)
        dbMigrator.migrate()
        logger.info("Database migration completed for schema $dbSchema")
    }

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val dslContext = createDslContext(cfg, 10)
        val daoFactory = PersonaDaoFactory(dslContext)

        builder.apply {
            addWorker { PersonaWriteVerticle(daoFactory) }
            addWorker { PersonaReadVerticle(daoFactory) }
            addGrpcService(PersonaService(vertx.eventBus()))
        }
    }
}

fun main() {
    val options: VertxOptions = VertxOptions().setEventLoopPoolSize(5).setWorkerPoolSize(10)
    val adapter = PersonaServiceApp(options)
    adapter.start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}
