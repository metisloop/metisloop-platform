package metisloop.workflow.flows.shared

import metisloop.services.browseragent.api.client.BrowserAgentServiceClient
import metisloop.services.model.api.client.ModelServiceClient

class NodeContext(
    val modelServiceClient: ModelServiceClient,
    val browserAgentServiceClient: BrowserAgentServiceClient,
)
