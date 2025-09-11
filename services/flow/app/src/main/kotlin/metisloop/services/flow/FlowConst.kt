package metisloop.services.flow

object FlowConst {

    object Config {
        const val APP_CONFIG = "app_config.json"
    }

    object VerticleAddress {
        const val WORKFLOW_COMMAND_ADDRESS = "workflow.command.address"
        const val WORKFLOW_EVENTS_ADDRESS = "workflow.events.address"
        const val CREATE_FLOW_ADDRESS = "workflow.create_flow.address"
        const val START_FLOW_RUN_ADDRESS = "workflow.start_flow_run.address"
        const val CANCEL_FLOW_RUN_ADDRESS = "workflow.cancel_flow_run.address"
        const val SUBMIT_FLOW_RUN_INPUT_ADDRESS = "workflow.submit_flow_run_input.address"
    }
}
