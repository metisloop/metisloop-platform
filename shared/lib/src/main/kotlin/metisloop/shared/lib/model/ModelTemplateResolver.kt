package metisloop.shared.lib.model

import com.google.cloud.storage.StorageOptions
import io.pebbletemplates.pebble.PebbleEngine
import io.pebbletemplates.pebble.loader.StringLoader
import io.vertx.core.json.JsonObject
import java.io.StringWriter
import java.nio.charset.StandardCharsets
import metisloop.shared.lib.SharedConst.Env.MODEL_PROMPTS_BUCKET
import metisloop.shared.proto.ModelProvider
import org.slf4j.LoggerFactory

/**
 * Resolves Pebble templates from GCS or classpath fallback for model service prompts.
 *
 * Usage:
 * ```kotlin
 * // Production with GCS and path prefix
 * val config = JsonObject().put("MODEL_PROMPTS_BUCKET", "my-templates-bucket")
 * val resolver = ModelTemplateResolver(config, "workflow/flows/scenario-runner-v1")
 * val (selection, resolvedText) = resolver.resolveTemplate("browser_agent_system.peb", mapOf("name" to "Alice"))
 * // Resolves to: workflow/flows/scenario-runner-v1/browser_agent_system.peb
 *
 * // Tests/Dev with classpath fallback (no bucket configured)
 * val config = JsonObject()
 * val resolver = ModelTemplateResolver(config, "workflow/flows/scenario-runner-v1")
 * val (selection, resolvedText) = resolver.resolveTemplate("browser_agent_system.peb", mapOf("name" to "Alice"))
 * ```
 */
class ModelTemplateResolver(config: JsonObject, private val pathPrefix: String) {

    private val logger = LoggerFactory.getLogger(this::class.java)

    private val pebbleEngine: PebbleEngine by lazy {
        PebbleEngine.Builder().loader(StringLoader()).build()
    }

    private var templateResolver: TemplateResolver

    init {
        val bucketName: String? = config.getString(MODEL_PROMPTS_BUCKET)
        templateResolver =
            if (bucketName != null) {
                require(bucketName.isNotBlank()) {
                    "Bucket Name must be provided and cannot be blank"
                }
                logger.info("ModelTemplateResolver initialized with GCS bucket: $bucketName")
                GcsTemplateResolver(bucketName)
            } else {
                logger.info("ModelTemplateResolver initialized with classpath fallback")
                ClassPathTemplateResolver()
            }
    }

    fun resolveTemplate(
        templateName: String,
        parameters: Map<String, Any>,
    ): Pair<ModelSelection, String> {
        val fullTemplatePath = "$pathPrefix/$templateName"
        try {
            val resolution = templateResolver.resolve(fullTemplatePath)
            val template = pebbleEngine.getTemplate(resolution.templateContent)
            val writer = StringWriter()
            template.evaluate(writer, parameters)
            val result = writer.toString()
            logger.info("Successfully resolved template: $templateName")
            return resolution.modelSelection to result
        } catch (e: Exception) {
            logger.error("Error resolving template: $templateName", e)
            throw RuntimeException("Failed to resolve template: $templateName", e)
        }
    }
}

private interface TemplateResolver {
    fun resolve(fullTemplatePath: String): TemplateResolution
}

private class GcsTemplateResolver(private val bucketName: String) : TemplateResolver {
    private val logger = LoggerFactory.getLogger(this::class.java)
    private val storage = StorageOptions.getDefaultInstance().service

    override fun resolve(fullTemplatePath: String): TemplateResolution {
        logger.info("Downloading template from GCS: $fullTemplatePath")
        val blob =
            storage.get(bucketName, fullTemplatePath)
                ?: throw IllegalArgumentException("Template not found in GCS: $fullTemplatePath")

        val metadata = blob.metadata
        val modelSelection =
            ModelSelection.fromMetadata(
                metadata?.get(MODEL_PROVIDER_METADATA_KEY),
                metadata?.get(MODEL_NAME_METADATA_KEY),
            )

        val content = String(blob.getContent(), StandardCharsets.UTF_8)
        logger.info(
            "Downloaded gs://$bucketName/$fullTemplatePath (vendor=${modelSelection.vendor}, model=${modelSelection.name})"
        )
        return TemplateResolution(modelSelection, content)
    }
}

private class ClassPathTemplateResolver : TemplateResolver {
    private val logger = LoggerFactory.getLogger(this::class.java)

    override fun resolve(fullTemplatePath: String): TemplateResolution {
        logger.info("Loading template from classpath: $fullTemplatePath")
        val resourcePath = "/$fullTemplatePath"
        val content =
            javaClass.getResourceAsStream(resourcePath)?.bufferedReader().use { it?.readText() }
                ?: throw IllegalArgumentException(
                    "Template not found on classpath: $fullTemplatePath"
                )
        return TemplateResolution(ModelSelection.DEFAULT, content)
    }
}

data class ModelSelection(val vendor: ModelProvider, val name: String) {
    companion object {
        val DEFAULT =
            ModelSelection(ModelProvider.MODEL_PROVIDER_GROQ, ModelNames.Groq.Chat.LLAMA_4_MAVERICK)

        fun fromMetadata(vendorValue: String?, modelName: String?): ModelSelection {
            val vendor = vendorValue?.trim().orEmpty()
            val name = modelName?.trim().orEmpty()

            if (vendor.isEmpty() || name.isEmpty()) {
                return DEFAULT
            }

            return parseVendor(vendor)?.let { ModelSelection(it, name) } ?: DEFAULT
        }

        private fun parseVendor(vendor: String): ModelProvider? {
            val normalized = vendor.trim()
            val directMatch =
                when (normalized.lowercase()) {
                    "openai" -> ModelProvider.MODEL_PROVIDER_OPENAI
                    "anthropic" -> ModelProvider.MODEL_PROVIDER_ANTHROPIC
                    "groq" -> ModelProvider.MODEL_PROVIDER_GROQ
                    else -> null
                }

            if (directMatch != null) {
                return directMatch
            }

            return ModelProvider.entries.firstOrNull {
                it != ModelProvider.MODEL_PROVIDER_UNSPECIFIED &&
                    it.name.equals(normalized, ignoreCase = true)
            }
        }
    }
}

private data class TemplateResolution(
    val modelSelection: ModelSelection,
    val templateContent: String,
)

private const val MODEL_PROVIDER_METADATA_KEY = "model_provider"
private const val MODEL_NAME_METADATA_KEY = "model_name"
