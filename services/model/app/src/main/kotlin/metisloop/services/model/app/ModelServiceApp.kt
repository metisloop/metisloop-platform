package metisloop.services.model.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.model.app.ModelServiceConst.Config.APP_CONFIG
import metisloop.services.model.app.api.ModelService
import metisloop.services.model.app.api.verticle.ChatGeneration
import metisloop.services.model.app.api.verticle.ImageGeneration
import metisloop.services.model.db.ModelDaoFactory
import metisloop.services.model.db.ModelDbConst
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.db.createDslContext
import metisloop.shared.lib.service.ServiceRouter
import metisloop.shared.proto.ModelVendor
import metisloop.shared.tools.db.DbMigrator

class ModelServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun beforeApp(cfg: JsonObject) {
        val dbSchema = ModelDbConst.SCHEMA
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
        val daoFactory = ModelDaoFactory(dslContext)

        builder.apply {
            val vendorClientFactory = VendorClientFactory(cfg)

            // Create chat verticles for chat-capable vendors
            chatVendors().forEach { vendor ->
                val client = vendorClientFactory.createClient(vendor)
                logger.info("Adding chat verticle for vendor: $vendor")
                addWorker(2) { ChatGeneration(vendor, client, daoFactory) }
            }

            // Create image verticles for image-capable vendors
            imageVendors().forEach { vendor ->
                val client = vendorClientFactory.createClient(vendor)
                logger.info("Adding image verticle for vendor: $vendor")
                addWorker(2) { ImageGeneration(vendor, client) }
            }

            val serviceRouter = ServiceRouter(vertx)
            addGrpcService(ModelService(serviceRouter))
        }
    }

    private fun imageVendors(): Set<ModelVendor> = setOf(ModelVendor.MODEL_VENDOR_OPENAI)

    private fun chatVendors(): Set<ModelVendor> =
        setOf(
            ModelVendor.MODEL_VENDOR_OPENAI,
            ModelVendor.MODEL_VENDOR_GROQ,
            //            ModelVendor.MODEL_VENDOR_ANTHROPIC,
        )
}

fun main() {
    ModelServiceApp().start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}
