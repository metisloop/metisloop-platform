package metisloop.services.model.app.api.processor

import io.pebbletemplates.pebble.PebbleEngine
import io.pebbletemplates.pebble.loader.StringLoader
import java.io.StringWriter
import java.util.concurrent.ConcurrentHashMap
import metisloop.services.model.api.ChatGenerationRequest
import metisloop.shared.lib.client.GcsFileDownloader
import org.slf4j.LoggerFactory

class PromptTemplateProcessor(
    private val gcsDownloader: GcsFileDownloader,
    private val bucketName: String,
) {

    private val logger = LoggerFactory.getLogger(this::class.java)
    private val templateCache = ConcurrentHashMap<String, String>()

    private val pebbleEngine: PebbleEngine by lazy {
        PebbleEngine.Builder().loader(StringLoader()).build()
    }

    fun processPrompt(prompt: ChatGenerationRequest.ChatMessage.Prompt): String {
        return when {
            prompt.hasPromptText() -> prompt.promptText
            prompt.hasPromptTemplate() -> processTemplate(prompt.promptTemplate)
            else -> ""
        }
    }

    private fun processTemplate(
        promptTemplate: ChatGenerationRequest.ChatMessage.Prompt.PromptTemplate
    ): String {
        try {
            val templateContent = getTemplateContent(promptTemplate.templateName)
            val template = pebbleEngine.getTemplate(templateContent)
            val writer = StringWriter()

            val parameters = promptTemplate.promptParametersMap.toMap()
            template.evaluate(writer, parameters)

            val result = writer.toString()
            logger.info("Successfully processed template: ${promptTemplate.templateName}")
            return result
        } catch (e: Exception) {
            logger.error("Error processing template: ${promptTemplate.templateName}", e)
            return "Error processing template: ${e.message}"
        }
    }

    private fun getTemplateContent(templateName: String): String {
        return templateCache.getOrPut(templateName) {
            logger.info("Downloading template from GCS: $templateName")
            val content = gcsDownloader.downloadAsString(bucketName, templateName)
            if (content == null) {
                logger.error("Template not found in GCS: $templateName")
                throw IllegalArgumentException("Template not found: $templateName")
            }
            content
        }
    }
}
