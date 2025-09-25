package metisloop.services.model.app

import com.google.cloud.storage.Storage
import com.google.cloud.storage.StorageOptions
import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.model.app.ModelServiceConst.Config.APP_CONFIG
import metisloop.services.model.app.ModelServiceConst.Env.MODEL_PROMPTS_BUCKET
import metisloop.services.model.app.api.ModelService
import metisloop.services.model.app.api.processor.PromptTemplateProcessor
import metisloop.services.model.app.api.verticle.ChatGeneration
import metisloop.services.model.app.api.verticle.ImageGeneration
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.client.GcsFileDownloader
import metisloop.shared.lib.service.ServiceRouter
import metisloop.shared.proto.ModelVendor

class ModelServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    var gcsClientFactory: () -> Storage = { StorageOptions.getDefaultInstance().service }

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        builder.apply {
            val vendorClientFactory = VendorClientFactory(cfg)

            // Initialize template processor if bucket is configured
            val templateProcessor = createTemplateProcessor(cfg)

            // Create chat verticles for chat-capable vendors
            chatVendors().forEach { vendor ->
                val client = vendorClientFactory.createClient(vendor)
                logger.info("Adding chat verticle for vendor: $vendor")
                addWorker(2) { ChatGeneration(vendor, client, templateProcessor) }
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

    private fun createTemplateProcessor(cfg: JsonObject): PromptTemplateProcessor? {
        val bucketName = cfg.getString(MODEL_PROMPTS_BUCKET)
        return if (bucketName != null) {
            val storage = gcsClientFactory()
            val gcsDownloader = GcsFileDownloader(storage)
            logger.info("Initialized template processor with bucket: $bucketName")
            PromptTemplateProcessor(gcsDownloader, bucketName)
        } else {
            logger.info("No template processor - MODEL_PROMPTS_BUCKET not configured")
            null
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
