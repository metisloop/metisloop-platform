package metisloop.services.model.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.model.ModelServiceConst.Config.APP_CONFIG
import metisloop.services.model.api.ModelService
import metisloop.services.model.api.chat.ChatGenerationVerticle
import metisloop.services.model.api.image.ImageGenerationVerticle
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.proto.ModelVendor

class ModelServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {
    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        builder.apply {
            val vendorClientFactory = VendorClientFactory(cfg)

            // Create chat verticles for chat-capable vendors
            chatVendors().forEach { vendor ->
                val client = vendorClientFactory.createClient(vendor)
                logger.info("Adding chat verticle for vendor: $vendor")
                addWorker(2) { ChatGenerationVerticle(vendor, client) }
            }

            // Create image verticles for image-capable vendors
            imageVendors().forEach { vendor ->
                val client = vendorClientFactory.createClient(vendor)
                logger.info("Adding image verticle for vendor: $vendor")
                addWorker(2) { ImageGenerationVerticle(vendor, client) }
            }

            addGrpcService(ModelService(vertx.eventBus()))
        }
    }

    private fun imageVendors(): Set<ModelVendor> = setOf(ModelVendor.MODEL_VENDOR_OPENAI)

    private fun chatVendors(): Set<ModelVendor> =
        setOf(
            ModelVendor.MODEL_VENDOR_OPENAI
            //            ModelVendor.MODEL_VENDOR_GROQ,
            //            ModelVendor.MODEL_VENDOR_ANTHROPIC,
        )
}

fun main() {
    ModelServiceApp().start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}
