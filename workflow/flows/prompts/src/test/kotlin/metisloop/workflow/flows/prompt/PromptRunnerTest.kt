package metisloop.workflow.flows.prompt

import metisloop.workflow.flows.prompt.template.StepGenerationContext
import metisloop.workflow.flows.prompt.template.StepGenerationPromptTemplate
import org.junit.jupiter.api.Test

class PromptRunnerTest {

    @Test
    fun `test prompt template rendering works correctly`() {
        val template = StepGenerationPromptTemplate()
        val context =
            StepGenerationContext(
                objectiveDescription = "Test objective",
                validationTarget = "Test target",
                personaDescription = "Test persona",
                personaTraits = listOf("trait1", "trait2"),
            )

        // Verify the template renders correctly
        val rendered = template.render(context)
        assert(rendered.contains("Test objective"))
        assert(rendered.contains("Test target"))
        assert(rendered.contains("Test persona"))
        assert(rendered.contains("trait1, trait2"))

        // Note: To test actual PromptRunner execution, use TestHarness to get a real
        // ModelServiceClient
        // Example: val response: MyResponse = PromptRunner.run(template, context,
        // testHarness.modelServiceClient)
    }
}
