package metisloop.services.interview.api

import io.grpc.stub.StreamObserver
import io.vertx.core.MultiMap

class InterviewService(private val client: InterviewServiceClient) {

    fun createSession(busHeaders: MultiMap, orgId: String, moderatorId: String): String {
        val response =
            client.createSession(
                busHeaders,
                createSessionRequest {
                    this.orgId = orgId
                    this.moderatorId = moderatorId
                },
            )
        return response.session.id
    }

    fun getSession(busHeaders: MultiMap, sessionId: String): InterviewSession? {
        val response =
            client.getSession(busHeaders, getSessionRequest { this.sessionId = sessionId })
        return if (response.hasSession()) response.session else null
    }

    fun addPersona(
        busHeaders: MultiMap,
        sessionId: String,
        personaId: String,
        context: PersonaContext,
    ) {
        client.addPersona(
            busHeaders,
            addPersonaRequest {
                this.sessionId = sessionId
                this.personaId = personaId
                this.context = context
            },
        )
    }

    fun removePersona(busHeaders: MultiMap, sessionId: String, personaId: String) {
        client.removePersona(
            busHeaders,
            removePersonaRequest {
                this.sessionId = sessionId
                this.personaId = personaId
            },
        )
    }

    fun streamSession(
        busHeaders: MultiMap,
        sessionId: String,
        observer: StreamObserver<SessionEvent>,
    ) {
        client.streamSession(
            busHeaders,
            streamSessionRequest { this.sessionId = sessionId },
            observer,
        )
    }

    fun sendMessage(busHeaders: MultiMap, sessionId: String, message: String) {
        client.sendMessage(
            busHeaders,
            sendMessageRequest {
                this.sessionId = sessionId
                this.message = message
            },
        )
    }
}
