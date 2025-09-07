package metisloop.test.sandbox.services

import metisloop.services.flow.api.startFlowRunRequest
import metisloop.test.shared.testSafely

fun main() = testSafely {
    it.startFlowService()

    val client = it.createFlowServiceClient()

    val response = client.startFlowRun(startFlowRunRequest { this.flowId = "ABC" })

    println(response)
}
