package metisloop.test.sandbox.services

import metisloop.services.model.app.api.client.singleTextMessage
import metisloop.test.shared.testSafely

fun main() = testSafely {
    it.startModelService()

    val client = it.createModelServiceClient().chatService()

    val response: Description =
        client.runChatRequest(singleTextMessage("describe what the earth looks like"))

    println(response)
}

data class Description(val description: String)
