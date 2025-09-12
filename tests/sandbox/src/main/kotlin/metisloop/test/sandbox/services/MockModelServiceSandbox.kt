package metisloop.test.sandbox.services

import metisloop.services.model.app.api.SubmitGenerationResponseKt.chatResponse
import metisloop.services.model.app.api.client.singleTextMessage
import metisloop.shared.lib.ext.toJsonStruct
import metisloop.test.shared.testSafely

fun main() = testSafely {
    it.startMockModelService(
        chatGenerator = {
            chatResponse {
                val steps = listOf(TestStep("step1", "blah1"), TestStep("step2", "blah2"))
                val response = TestStepsResponse(steps)
                this.jsonResponse = response.toJsonStruct()
            }
        }
    )

    val client = it.createModelServiceClient()

    val chatService = client.chatService()

    val response: TestStepsResponse = chatService.runChatRequest(singleTextMessage("test"))

    println(response)
}

/** Response data for step generation */
data class TestStepsResponse(val steps: List<TestStep>)

/** Individual step data */
data class TestStep(val name: String, val description: String)
