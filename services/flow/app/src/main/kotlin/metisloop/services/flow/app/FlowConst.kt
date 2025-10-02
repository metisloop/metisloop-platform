package metisloop.services.flow.app

object FlowConst {

    object Config {
        const val APP_CONFIG = "flow_config.json"
    }

    object VerticleAddress {
        const val FLOW_EVENTS_ADDRESS = "flow.events.address"

        const val STREAM_FLOW_EVENTS_ADDRESS = "flow.stream_events.address"
        const val CREATE_FLOW_ADDRESS = "flow.create_flow.address"
        const val GET_FLOW_ADDRESS = "flow.get_flow.address"
        const val LIST_FLOW_RUNS_ADDRESS = "flow.list_flow_runs.address"
        const val START_FLOW_RUN_ADDRESS = "flow.start_flow_run.address"
        const val CANCEL_FLOW_RUN_ADDRESS = "flow.cancel_flow_run.address"
        const val SUBMIT_FLOW_RUN_INPUT_ADDRESS = "flow.submit_flow_run_input.address"
        const val GET_LAST_FLOW_RUN_EVENT_ADDRESS = "flow.get_last_flow_run_event.address"
        const val LIST_PENDING_FLOW_RUN_INPUTS_ADDRESS = "flow.list_pending_flow_run_inputs.address"
    }
}
