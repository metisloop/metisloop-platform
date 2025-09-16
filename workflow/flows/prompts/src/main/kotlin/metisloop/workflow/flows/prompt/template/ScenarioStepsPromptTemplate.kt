package metisloop.workflow.flows.prompt.template

/** Context data for step generation prompts */
data class StepGenerationContext(
    val objectiveDescription: String,
    val validationTarget: String,
    val personaDescription: String,
    val personaTraits: List<String>,
)

/** Response data for step generation */
data class StepsResponse(val steps: List<Step>)

/** Individual step data */
data class Step(val name: String, val description: String)

/** Template for generating scenario steps */
class StepGenerationPromptTemplate :
    metisloop.workflow.flows.prompt.PromptTemplate<StepGenerationContext> {

    private val template =
        """
You are a test scenario generator. Create 1–2 concrete, executable test steps for the given objective.

Objective: {{objectiveDescription}}
Validation Target: {{validationTarget}}
Persona: {{personaDescription}}
Traits: {{personaTraits}}

Each step must include:

name: a short, descriptive title

description: clear, actionable instructions

Guidelines:

Steps must be specific and directly validate the objective.

Do not include opening a browser or navigating to a URL.

Combine small actions into a single meaningful step (e.g., entering text + submitting).

Focus only on actions possible from the current page.
"""

    override fun render(context: StepGenerationContext): String {
        return template
            .replace("{{objectiveDescription}}", context.objectiveDescription)
            .replace("{{validationTarget}}", context.validationTarget)
            .replace("{{personaDescription}}", context.personaDescription)
            .replace("{{personaTraits}}", context.personaTraits.joinToString(", "))
            .trimIndent()
    }
}
