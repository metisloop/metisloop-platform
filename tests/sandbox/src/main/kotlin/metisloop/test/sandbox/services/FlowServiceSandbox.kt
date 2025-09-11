package metisloop.test.sandbox.services

import metisloop.services.flow.api.startFlowRunRequest
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely

fun main() = testSafely {
    val dbCredentials = it.startDatabase()

    it.startFlowService(metisloop.test.shared.FLOW_SERVICE_PORT, createDbConfigStore(dbCredentials))

    val client = it.createFlowServiceClient()

    val response = client.startFlowRun(startFlowRunRequest { this.flowId = "ABC" })

    println(response)
}
