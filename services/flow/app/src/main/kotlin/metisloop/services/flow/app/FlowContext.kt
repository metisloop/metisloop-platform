package metisloop.services.flow.app

import metisloop.services.flow.db.FlowDaoFactory
import metisloop.services.model.api.client.ModelServiceClient
import metisloop.workflow.flows.shared.FlowRegistry

data class FlowContext(
    val modelServiceClient: ModelServiceClient,
    val flowRegistry: FlowRegistry,
    val daoFactory: FlowDaoFactory,
)
