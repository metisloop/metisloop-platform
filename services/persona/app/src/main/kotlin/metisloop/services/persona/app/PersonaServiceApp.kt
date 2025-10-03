package metisloop.services.persona.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.model.api.client.ModelServiceClient
import metisloop.services.persona.app.PersonaConst.Config.APP_CONFIG
import metisloop.services.persona.app.api.PersonaService
import metisloop.services.persona.app.api.verticles.CreatePersona
import metisloop.services.persona.app.api.verticles.GenerateAttributes
import metisloop.services.persona.app.api.verticles.GenerateSummary
import metisloop.services.persona.app.api.verticles.GenerateWeights
import metisloop.services.persona.app.api.verticles.GetPersona
import metisloop.services.persona.app.api.verticles.GetPersonaPrompt
import metisloop.services.persona.app.api.verticles.ListPersonas
import metisloop.services.persona.app.api.verticles.UpdatePersona
import metisloop.services.persona.db.PersonaDaoFactory
import metisloop.services.persona.db.PersonaDbConst
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.db.createDslContext
import metisloop.shared.lib.model.ModelTemplateResolver
import metisloop.shared.lib.service.ServiceAuthInterceptor
import metisloop.shared.lib.service.ServiceRouter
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

        val modelServiceClient = registerClient { ModelServiceClient(vertx, cfg) }

        // Create ModelTemplateResolver with fallback to classpath
        val modelTemplateResolver = ModelTemplateResolver(cfg, "services/persona")

        val personaContext = PersonaContext(modelServiceClient, daoFactory, modelTemplateResolver)

        builder.apply {
            addWorker { CreatePersona(daoFactory) }
            addWorker { UpdatePersona(daoFactory) }
            addWorker { GetPersona(daoFactory) }
            addWorker { ListPersonas(daoFactory) }
            addWorker { GenerateAttributes(personaContext) }
            addWorker { GenerateWeights(personaContext) }
            addWorker { GenerateSummary(personaContext) }
            addWorker { GetPersonaPrompt(personaContext) }

            addGrpcInterceptor(ServiceAuthInterceptor(emptyList()))

            val router = ServiceRouter(vertx)
            addGrpcService(PersonaService(router))
        }
    }
}

fun main() {
    PersonaServiceApp().start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}

data class PersonaContext(
    val modelServiceClient: ModelServiceClient,
    val daoFactory: PersonaDaoFactory,
    val modelTemplateResolver: ModelTemplateResolver,
)
