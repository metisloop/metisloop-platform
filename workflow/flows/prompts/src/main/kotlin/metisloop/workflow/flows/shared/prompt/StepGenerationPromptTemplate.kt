package metisloop.workflow.flows.shared.prompt

/** Context data for step generation prompts */
data class StepGenerationContext(
    val objectiveDescription: String,
    val validationTarget: String,
    val personaDescription: String,
    val personaTraits: List<String>,
)

/** Template for generating test scenario steps */
class StepGenerationPromptTemplate : PromptTemplate<StepGenerationContext> {

    private val template =
        """
        You are a test scenario generator. Generate detailed test steps for the following objective.
        
        Objective: ${'$'}{objectiveDescription}
        Validation Target: ${'$'}{validationTarget}
        
        Persona: ${'$'}{personaDescription}
        Traits: ${'$'}{personaTraits}
        
        Generate 3-5 specific, actionable test steps that a ${'$'}{personaDescription} would perform to validate this objective.
        Each step should be concrete and executable.
        
        For each step, provide:
        - name: A concise title for the step
        - description: A detailed description of what to do
    """

    override fun render(context: StepGenerationContext): String {
        return template
            .replace("\${objectiveDescription}", context.objectiveDescription)
            .replace("\${validationTarget}", context.validationTarget)
            .replace("\${personaDescription}", context.personaDescription)
            .replace("\${personaTraits}", context.personaTraits.joinToString(", "))
            .trimIndent()
    }
}
