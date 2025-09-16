package metisloop.workflow.flows.shared.prompt

import io.pebbletemplates.pebble.PebbleEngine
import io.pebbletemplates.pebble.loader.ClasspathLoader
import java.io.StringWriter

object TemplateEngine {

    private val engine: PebbleEngine by lazy {
        PebbleEngine.Builder()
            .loader(
                ClasspathLoader().apply {
                    prefix = "templates" // looks under resources/templates
                    suffix = ".peb"
                }
            )
            .build()
    }

    fun render(templateName: String, params: () -> Iterable<Pair<String, Any>>): String {
        val template = engine.getTemplate(templateName)
        val writer = StringWriter()
        template.evaluate(writer, params().toMap())
        return writer.toString()
    }
}
