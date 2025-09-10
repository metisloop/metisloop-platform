package metisloop.tests.integration.sevice

import junit.framework.Assert.assertEquals
import metisloop.services.flow.api.observer.FlowEventsObserver
import metisloop.services.model.api.SubmitGenerationResponseKt.chatResponse
import metisloop.shared.lib.ext.toJsonStruct
import metisloop.test.shared.testSafely
import metisloop.workflow.flows.prompt.template.Step
import metisloop.workflow.flows.prompt.template.StepsResponse
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariosteps.ScenarioStepsInputBuilder
import metisloop.workflows.flows.scenariosteps.v1.ScenarioStepsEvent
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class FlowServiceIntegrationTest {

    @Test
    fun `Spin up Scenario Steps multiple times`() = testSafely { testHarness ->

        testHarness.startMockModelService(
            chatGenerator = {
                chatResponse {
                    val steps =
                        listOf(
                            Step("open_page", "Open the registration page"),
                            Step("fill_form", "Fill out registration form with valid data"),
                            Step("submit", "Submit the registration form"),
                            Step("verify_success", "Verify registration success message"),
                            Step("check_email", "Check confirmation email was sent"),
                        )
                    val response = StepsResponse(steps)
                    this.jsonResponse = response.toJsonStruct()
                }
            }
        )

        testHarness.startFlowService()

        val client = testHarness.createFlowServiceClient()

        val service = client.service()


        repeat(2) {
            FlowEventsObserver(ScenarioStepsEvent.parser()).use { observer ->
                val input = ScenarioStepsInputBuilder()
                    .setPeronsa("Blah", listOf(""))
                    .setObjective("bb", "ff")
                    .build()

                service.createAndRunFlow(FlowName.SCENARIO_STEPS_V1, input, observer.observe())

                observer.awaitFinish(10.seconds)

                Assertions.assertEquals(3, observer.flowEvents().size)
            }
        }


    }
}