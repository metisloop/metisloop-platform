package metisloop.gateways.metis.app

object MetisConst {

    object Config {
        const val APP_CONFIG = "metis_config.json"
    }

    object PersonaAddress {
        const val GET_PERSONA_ADDRESS = "persona.get.address"
        const val LIST_PERSONAS_ADDRESS = "persona.list.address"
        const val CREATE_PERSONA_ADDRESS = "persona.create.address"
        const val UPDATE_PERSONA_ADDRESS = "persona.update.address"
        const val GENERATE_ATTRIBUTES_ADDRESS = "persona.generate_attributes.address"
        const val GENERATE_WEIGHTS_ADDRESS = "persona.generate_weights.address"
        const val GENERATE_SUMMARY_ADDRESS = "persona.generate_summary.address"
    }

    object ScenarioAddress {
        const val LIST_SCENARIOS_ADDRESS = "scenario.list.address"
        const val LIST_SCENARIO_RUNS_ADDRESS = "scenario.runs.list.address"
        const val STREAM_SCENARIO_RUN_ADDRESS = "scenario.runs.stream.address"
        const val CREATE_SCENARIO_ADDRESS = "scenario.create.address"
        const val RUN_SCENARIO_ADDRESS = "scenario.run.address"
        const val GET_SCENARIO_ADDRESS = "scenario.get.address"
        const val GET_SCENARIO_RUN_ADDRESS = "scenario.get_run.address"
        const val PREVIEW_OBJECTIVES_ADDRESS = "scenario.preview_objectives.address"
    }

    object AccountAddress {
        const val LOGIN_USER_ADDRESS = "account.login.address"
        const val GET_USER_ADDRESS = "account.getUser.address"
        const val UPDATE_USER_ADDRESS = "account.updateUser.address"
        const val GET_ORGANIZATION_ADDRESS = "account.getOrganization.address"
        const val UPDATE_ORGANIZATION_ADDRESS = "account.updateOrganization.address"
        const val LIST_ORGANIZATION_USERS_ADDRESS = "account.listOrganizationUsers.address"
    }

    object InterviewAddress {
        const val CREATE_SESSION_ADDRESS = "interview.create_session.address"
        const val GET_SESSION_ADDRESS = "interview.get_session.address"
        const val ADD_PERSONA_ADDRESS = "interview.add_persona.address"
        const val REMOVE_PERSONA_ADDRESS = "interview.remove_persona.address"
        const val STREAM_SESSION_ADDRESS = "interview.stream_session.address"
        const val SEND_MESSAGE_ADDRESS = "interview.send_message.address"
    }
}
