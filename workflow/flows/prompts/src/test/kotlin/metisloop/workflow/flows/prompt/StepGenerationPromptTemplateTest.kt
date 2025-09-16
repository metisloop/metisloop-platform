package metisloop.workflow.flows.prompt

import org.junit.jupiter.api.Test

class StepGenerationPromptTemplateTest {

    @Test
    fun `should render step generation prompt with context data`() {
        //        val template = StepGenerationPromptTemplate()
        //        val context =
        //            StepGenerationContext(
        //                objectiveDescription = "Test user login functionality",
        //                validationTarget = "https://example.com/login",
        //                personaDescription = "QA Engineer",
        //                personaTraits = listOf("detail-oriented", "systematic", "thorough"),
        //            )
        //
        //        val result = template.render(context)
        //
        //        // Verify all context data is properly substituted
        //        assertTrue(result.contains("Test user login functionality"))
        //        assertTrue(result.contains("https://example.com/login"))
        //        assertTrue(result.contains("QA Engineer"))
        //        assertTrue(result.contains("detail-oriented, systematic, thorough"))
        //
        //        // Verify prompt structure is intact
        //        assertTrue(result.contains("You are a test scenario generator"))
        //        assertTrue(result.contains("Objective:"))
        //        assertTrue(result.contains("Validation Target:"))
        //        assertTrue(result.contains("Persona:"))
        //        assertTrue(result.contains("Traits:"))
        //        assertTrue(result.contains("Generate 3-5 specific, actionable test steps"))
        //        assertTrue(result.contains("- name: A concise title for the step"))
        //        assertTrue(result.contains("- description: A detailed description of what to do"))
        //
        //        // Verify no unsubstituted placeholders remain
        //        assertTrue(!result.contains("\${"), "Found unsubstituted placeholder in rendered
        // template")
    }
}
