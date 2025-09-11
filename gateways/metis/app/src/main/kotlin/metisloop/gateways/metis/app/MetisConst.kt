package metisloop.gateways.metis.app

object MetisConst {

    object Config {
        const val APP_CONFIG = "metis_config.json"
    }

    object PersonaAddress {
        const val GET_PERSONA_ADDRESS = "persona.get.address"
        const val LIST_PERSONAS_ADDRESS = "persona.list.address"
        const val CREATE_PERSONA_ADDRESS = "persona.create.address"
        const val DELETE_PERSONA_ADDRESS = "persona.delete.address"
    }

    object ScenarioAddress {
        const val LIST_SCENARIOS_ADDRESS = "scenario.list.address"
        const val LIST_SCENARIO_RUNS_ADDRESS = "scenario.runs.list.address"
        const val STREAM_SCENARIO_RUN_ADDRESS = "scenario.runs.stream.address"
        const val CREATE_SCENARIO_ADDRESS = "scenario.create.address"
        const val RUN_SCENARIO_ADDRESS = "scenario.run.address"
    }
}
