package metisloop.workflow.flows.shared.prompt

/** Base interface for prompt templates that can be rendered with context data */
interface PromptTemplate<T> {
    /**
     * Renders the prompt template with the provided context data
     *
     * @param context The context data to render the template with
     * @return The rendered prompt string
     */
    fun render(context: T): String
}
