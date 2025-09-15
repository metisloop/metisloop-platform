package metisloop.workflow.flows.shared

import metisloop.services.browseruse.api.client.BrowserUseServiceClient
import metisloop.services.model.api.client.ModelServiceClient

class NodeContext(
    val modelServiceClient: ModelServiceClient,
    val browserUseServiceClient: BrowserUseServiceClient,
)
