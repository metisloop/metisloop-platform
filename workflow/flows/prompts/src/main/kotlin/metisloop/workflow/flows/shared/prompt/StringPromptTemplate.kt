package metisloop.workflow.flows.shared.prompt

/** A simple string-based prompt template that supports parameter substitution */
class StringPromptTemplate(private val template: String) : PromptTemplate<Map<String, Any>> {

    override fun render(context: Map<String, Any>): String {
        var result = template
        context.forEach { (key, value) -> result = result.replace("\${$key}", value.toString()) }
        return result.trimIndent()
    }
}
