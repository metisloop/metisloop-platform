package metisloop.services.persona.app

object PersonaConst {

    object Config {
        const val APP_CONFIG = "persona_config.json"
    }

    object VerticleAddress {
        const val CREATE_PERSONA_ADDRESS = "persona.create.address"
        const val UPDATE_PERSONA_ADDRESS = "persona.update.address"
        const val GET_PERSONA_ADDRESS = "persona.get.address"
        const val LIST_PERSONAS_ADDRESS = "persona.list.address"
        const val GENERATE_ATTRIBUTES_ADDRESS = "persona.generate_attributes.address"
        const val GENERATE_WEIGHTS_ADDRESS = "persona.generate_weights.address"
        const val GENERATE_SUMMARY_ADDRESS = "persona.generate_summary.address"
        const val GET_PERSONA_PROMPT_ADDRESS = "persona.get_persona_prompt.address"
    }
}
