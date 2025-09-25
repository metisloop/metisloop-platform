package metisloop.shared.lib.client

import io.pebbletemplates.pebble.PebbleEngine
import io.pebbletemplates.pebble.loader.StringLoader
import java.io.StringWriter
import java.util.concurrent.ConcurrentHashMap
import org.slf4j.LoggerFactory

/**
 * Resolves Pebble templates from GCS or classpath fallback for model service prompts.
 *
 * Usage:
 * ```kotlin
 * // Production with GCS and path prefix
 * val resolver = ModelTemplateResolver(gcsDownloader, "my-templates-bucket", "workflow/flows/scenario-runner-v1")
 * val resolvedText = resolver.resolveTemplate("browser_agent_system.peb", mapOf("name" to "Alice"))
 * // Resolves to: workflow/flows/scenario-runner-v1/browser_agent_system.peb
 *
 * // Tests/Dev with classpath fallback
 * val resolver = ModelTemplateResolver(gcsDownloader, null, "workflow/flows/scenario-runner-v1")
 * val resolvedText = resolver.resolveTemplate("browser_agent_system.peb", mapOf("name" to "Alice"))
 * ```
 */
class ModelTemplateResolver(
    private val gcsDownloader: GcsFileDownloader,
    private val bucketName: String?,
    private val pathPrefix: String? = null,
) {

    private val logger = LoggerFactory.getLogger(this::class.java)
    private val templateCache = ConcurrentHashMap<String, String>()

    private val pebbleEngine: PebbleEngine by lazy {
        PebbleEngine.Builder().loader(StringLoader()).build()
    }

    init {
        if (bucketName != null) {
            require(bucketName.isNotBlank()) { "Bucket Name must be provided and cannot be blank" }
            logger.info("ModelTemplateResolver initialized with GCS bucket: $bucketName")
        } else {
            logger.info("ModelTemplateResolver initialized with classpath fallback")
        }
    }

    fun resolveTemplate(templateName: String, parameters: Map<String, String>): String {
        try {
            val templateContent = getTemplateContent(templateName)
            val template = pebbleEngine.getTemplate(templateContent)
            val writer = StringWriter()

            template.evaluate(writer, parameters)

            val result = writer.toString()
            logger.info("Successfully resolved template: $templateName")
            return result
        } catch (e: Exception) {
            logger.error("Error resolving template: $templateName", e)
            throw RuntimeException("Failed to resolve template: $templateName", e)
        }
    }

    private fun getTemplateContent(templateName: String): String {
        val fullTemplatePath =
            if (pathPrefix != null) {
                "$pathPrefix/$templateName"
            } else {
                templateName
            }

        return templateCache.getOrPut(fullTemplatePath) {
            if (bucketName != null) {
                // Use GCS for production
                logger.info("Downloading template from GCS: $fullTemplatePath")
                val content = gcsDownloader.downloadAsString(bucketName, fullTemplatePath)
                if (content == null) {
                    logger.error("Template not found in GCS: $fullTemplatePath")
                    throw IllegalArgumentException("Template not found in GCS: $fullTemplatePath")
                }
                content
            } else {
                // Use classpath fallback for tests/dev
                logger.info("Loading template from classpath: $fullTemplatePath")
                val resourcePath = "/$fullTemplatePath"
                val inputStream = javaClass.getResourceAsStream(resourcePath)
                if (inputStream == null) {
                    logger.error("Template not found on classpath: $resourcePath")
                    throw IllegalArgumentException(
                        "Template not found on classpath: $fullTemplatePath"
                    )
                }
                inputStream.bufferedReader().use { it.readText() }
            }
        }
    }
}
