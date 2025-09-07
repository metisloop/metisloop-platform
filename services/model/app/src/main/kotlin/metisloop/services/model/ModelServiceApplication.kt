package metisloop.services.model

import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.model.ModelServiceConst.Config.COMPONENT_CONFIG
import metisloop.services.model.api.ModelService
import metisloop.services.model.api.chat.ChatGenerationVerticle
import metisloop.services.model.api.image.ImageGenerationVerticle
import metisloop.shared.lib.Application
import metisloop.shared.lib.ApplicationBuilder
import metisloop.shared.lib.createEnvConfigStore
import metisloop.shared.lib.createFileConfigStore
import metisloop.shared.proto.ModelVendor

class ModelAdapterApplication(vertxOptions: VertxOptions = VertxOptions()) :
    Application(vertxOptions) {
    override fun buildApplication(builder: ApplicationBuilder, cfg: JsonObject) {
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
            ModelVendor.MODEL_VENDOR_OPENAI,
            ModelVendor.MODEL_VENDOR_GROQ,
            ModelVendor.MODEL_VENDOR_ANTHROPIC,
        )
}

fun main() {
    ModelAdapterApplication().start(createEnvConfigStore(), createFileConfigStore(COMPONENT_CONFIG))
}
