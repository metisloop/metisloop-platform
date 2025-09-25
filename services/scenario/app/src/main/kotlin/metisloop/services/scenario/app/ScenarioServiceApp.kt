package metisloop.services.scenario.app

import com.google.cloud.storage.Storage
import com.google.cloud.storage.StorageOptions
import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.client.FlowServiceClient
import metisloop.services.model.api.client.ModelServiceClient
import metisloop.services.persona.api.PersonaServiceClient
import metisloop.services.scenario.app.ScenarioConst.Config.APP_CONFIG
import metisloop.services.scenario.app.api.ScenarioService
import metisloop.services.scenario.app.api.verticles.CreateScenario
import metisloop.services.scenario.app.api.verticles.GetScenario
import metisloop.services.scenario.app.api.verticles.ListScenarioRuns
import metisloop.services.scenario.app.api.verticles.ListScenarios
import metisloop.services.scenario.app.api.verticles.PreviewObjectives
import metisloop.services.scenario.app.api.verticles.RunScenario
import metisloop.services.scenario.app.api.verticles.StreamScenario
import metisloop.services.scenario.db.ScenarioDaoFactory
import metisloop.services.scenario.db.ScenarioDbConst
import metisloop.shared.lib.SharedConst.Env.MODEL_PROMPTS_BUCKET
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.client.GcsFileDownloader
import metisloop.shared.lib.client.GcsUrlSigner
import metisloop.shared.lib.client.ModelTemplateResolver
import metisloop.shared.lib.db.createDslContext
import metisloop.shared.lib.service.ServiceAuthInterceptor
import metisloop.shared.lib.service.ServiceRouter
import metisloop.shared.tools.db.DbMigrator

class ScenarioServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    var gcsClientFactory: () -> Storage = { StorageOptions.getDefaultInstance().service }

    override fun beforeApp(cfg: JsonObject) {
        DbMigrator.of(cfg, ScenarioDbConst.SCHEMA).migrate()
    }

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val dslContext = createDslContext(cfg, 10)
        val daoFactory = ScenarioDaoFactory(dslContext)

        val flowServiceClient = registerClient { FlowServiceClient(vertx, cfg) }
        val personaServiceClient = registerClient { PersonaServiceClient(vertx, cfg) }
        val modelServiceClient = registerClient { ModelServiceClient(vertx, cfg) }

        // Initialize GCS URL signer
        val gcsUrlSigner = GcsUrlSigner(gcsClientFactory())

        // Create ModelTemplateResolver with fallback to classpath
        val bucketName = cfg.getString(MODEL_PROMPTS_BUCKET)
        val storage = gcsClientFactory()
        val gcsDownloader = GcsFileDownloader(storage)
        val modelTemplateResolver =
            ModelTemplateResolver(gcsDownloader, bucketName, "services/scenario")

        val scenarioContext =
            ScenarioContext(
                flowServiceClient,
                personaServiceClient,
                modelServiceClient,
                daoFactory,
                gcsUrlSigner,
                modelTemplateResolver,
            )

        builder.apply {
            addWorker { RunScenario(scenarioContext) }
            addWorker { CreateScenario(scenarioContext) }
            addWorker { StreamScenario(scenarioContext) }
            addWorker { RunScenario(scenarioContext) }
            addWorker { ListScenarioRuns(scenarioContext) }
            addWorker { ListScenarios(scenarioContext) }
            addWorker { GetScenario(scenarioContext) }
            addWorker { PreviewObjectives(scenarioContext) }

            addGrpcInterceptor(ServiceAuthInterceptor(emptyList()))

            val router = ServiceRouter(vertx)
            addGrpcService(ScenarioService(router))
        }
    }
}

fun main() {
    ScenarioServiceApp().start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}

data class ScenarioContext(
    val flowServiceClient: FlowServiceClient,
    val personaServiceClient: PersonaServiceClient,
    val modelServiceClient: ModelServiceClient,
    val daoFactory: ScenarioDaoFactory,
    val gcsUrlSigner: GcsUrlSigner,
    val modelTemplateResolver: ModelTemplateResolver,
)
