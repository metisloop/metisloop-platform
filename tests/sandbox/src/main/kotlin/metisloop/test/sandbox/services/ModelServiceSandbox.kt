package metisloop.test.sandbox.services

import metisloop.services.model.api.client.singleTextMessage
import metisloop.test.shared.MODEL_SERVICE_PORT
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely

fun main() = testSafely {
    val credentials = it.startDatabase()

    it.startModelService(MODEL_SERVICE_PORT, createDbConfigStore(credentials))

    val client = it.createModelServiceClient().chatService()

    val response: Description =
        client.runChatRequest(singleTextMessage("describe what the earth looks like"))

    println(response)
}

data class Description(val description: String)
