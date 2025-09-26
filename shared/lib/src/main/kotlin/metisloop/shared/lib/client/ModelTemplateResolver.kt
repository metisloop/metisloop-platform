package metisloop.shared.lib.client

import com.google.cloud.storage.StorageOptions
import com.google.common.base.Stopwatch
import io.pebbletemplates.pebble.PebbleEngine
import io.pebbletemplates.pebble.loader.StringLoader
import io.vertx.core.json.JsonObject
import java.io.StringWriter
import java.util.concurrent.TimeUnit
import metisloop.shared.lib.SharedConst.Env.MODEL_PROMPTS_BUCKET
import org.slf4j.LoggerFactory

/**
 * Resolves Pebble templates from GCS or classpath fallback for model service prompts.
 *
 * Usage:
 * ```kotlin
 * // Production with GCS and path prefix
 * val config = JsonObject().put("MODEL_PROMPTS_BUCKET", "my-templates-bucket")
 * val resolver = ModelTemplateResolver(config, "workflow/flows/scenario-runner-v1")
 * val resolvedText = resolver.resolveTemplate("browser_agent_system.peb", mapOf("name" to "Alice"))
 * // Resolves to: workflow/flows/scenario-runner-v1/browser_agent_system.peb
 *
 * // Tests/Dev with classpath fallback (no bucket configured)
 * val config = JsonObject()
 * val resolver = ModelTemplateResolver(config, "workflow/flows/scenario-runner-v1")
 * val resolvedText = resolver.resolveTemplate("browser_agent_system.peb", mapOf("name" to "Alice"))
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

    fun resolveTemplate(templateName: String, parameters: Map<String, String>): String {
        val fullTemplatePath = "$pathPrefix/$templateName"
        val sw = Stopwatch.createStarted()
        try {
            val templateContent = templateResolver.resolve(fullTemplatePath)
            val template = pebbleEngine.getTemplate(templateContent)
            val writer = StringWriter()
            template.evaluate(writer, parameters)
            val result = writer.toString()
            logger.info("Successfully resolved template: $templateName")
            return result
        } catch (e: Exception) {
            logger.error("Error resolving template: $templateName", e)
            throw RuntimeException("Failed to resolve template: $templateName", e)
        } finally {
            sw.stop()
            logger.info(
                "Time elapsed to retrieve template $templateName : ${sw.elapsed(TimeUnit.MILLISECONDS)}"
            )
        }
    }
}

private interface TemplateResolver {
    fun resolve(fullTemplatePath: String): String
}

private class GcsTemplateResolver(private val bucketName: String) : TemplateResolver {
    private val logger = LoggerFactory.getLogger(this::class.java)
    private val gcsDownloader = GcsFileDownloader(StorageOptions.getDefaultInstance().service)

    override fun resolve(fullTemplatePath: String): String {
        logger.info("Downloading template from GCS: $fullTemplatePath")
        return gcsDownloader.downloadAsString(bucketName, fullTemplatePath)
            ?: throw IllegalArgumentException("Template not found in GCS: $fullTemplatePath")
    }
}

private class ClassPathTemplateResolver : TemplateResolver {
    private val logger = LoggerFactory.getLogger(this::class.java)

    override fun resolve(fullTemplatePath: String): String {
        logger.info("Loading template from classpath: $fullTemplatePath")
        val resourcePath = "/$fullTemplatePath"
        return javaClass.getResourceAsStream(resourcePath)?.bufferedReader().use { it?.readText() }
            ?: throw IllegalArgumentException("Template not found on classpath: $fullTemplatePath")
    }
}
