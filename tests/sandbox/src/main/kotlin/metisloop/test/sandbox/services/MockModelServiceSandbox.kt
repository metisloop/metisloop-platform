package metisloop.test.sandbox.services

import metisloop.services.model.api.SubmitGenerationResponseKt.chatResponse
import metisloop.services.model.api.submitGenerationRequest
import metisloop.test.shared.testSafely

fun main() = testSafely {
    it.startMockModelService(chatGenerator = { chatResponse { this.textResponse = "Hello World" } })

    val client = it.createModelServiceClient()

    val response = client.submitGeneration(submitGenerationRequest {})

    println(response)
}
