package metisloop.services.interview.app

object InterviewConst {
    object Config {
        const val APP_CONFIG = "interview_config.json"
    }

    object VerticleAddress {
        const val CREATE_SESSION_ADDRESS = "interview.create-session"
        const val GET_SESSION_ADDRESS = "interview.get-session"
        const val ADD_PERSONA_ADDRESS = "interview.add-persona"
        const val REMOVE_PERSONA_ADDRESS = "interview.remove-persona"
        const val STREAM_SESSION_ADDRESS = "interview.stream-session"
        const val SEND_MESSAGE_ADDRESS = "interview.send-message"
    }
}
