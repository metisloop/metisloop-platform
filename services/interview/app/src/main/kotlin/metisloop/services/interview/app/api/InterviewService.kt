package metisloop.services.interview.app.api

import kotlinx.coroutines.flow.Flow
import metisloop.services.interview.api.AddPersonaRequest
import metisloop.services.interview.api.AddPersonaResponse
import metisloop.services.interview.api.CreateSessionRequest
import metisloop.services.interview.api.CreateSessionResponse
import metisloop.services.interview.api.GetSessionRequest
import metisloop.services.interview.api.GetSessionResponse
import metisloop.services.interview.api.InterviewServiceGrpcKt
import metisloop.services.interview.api.RemovePersonaRequest
import metisloop.services.interview.api.RemovePersonaResponse
import metisloop.services.interview.api.SendMessageRequest
import metisloop.services.interview.api.SendMessageResponse
import metisloop.services.interview.api.SessionEvent
import metisloop.services.interview.api.StreamSessionRequest
import metisloop.services.interview.api.addPersonaResponse
import metisloop.services.interview.api.createSessionResponse
import metisloop.services.interview.api.getSessionResponse
import metisloop.services.interview.api.removePersonaResponse
import metisloop.services.interview.api.sendMessageResponse
import metisloop.services.interview.app.InterviewConst
import metisloop.shared.lib.service.ServiceRouter

class InterviewService(val router: ServiceRouter) :
    InterviewServiceGrpcKt.InterviewServiceCoroutineImplBase() {

    override suspend fun createSession(request: CreateSessionRequest): CreateSessionResponse =
        router.authRequest(
            InterviewConst.VerticleAddress.CREATE_SESSION_ADDRESS,
            request,
            onError = { errorStatus -> createSessionResponse { this.status = errorStatus } },
        )

    override suspend fun getSession(request: GetSessionRequest): GetSessionResponse =
        router.authRequest(
            InterviewConst.VerticleAddress.GET_SESSION_ADDRESS,
            request,
            onError = { errorStatus -> getSessionResponse { this.status = errorStatus } },
        )

    override suspend fun addPersona(request: AddPersonaRequest): AddPersonaResponse =
        router.authRequest(
            InterviewConst.VerticleAddress.ADD_PERSONA_ADDRESS,
            request,
            onError = { errorStatus -> addPersonaResponse { this.status = errorStatus } },
        )

    override suspend fun removePersona(request: RemovePersonaRequest): RemovePersonaResponse =
        router.authRequest(
            InterviewConst.VerticleAddress.REMOVE_PERSONA_ADDRESS,
            request,
            onError = { errorStatus -> removePersonaResponse { this.status = errorStatus } },
        )

    override fun streamSession(request: StreamSessionRequest): Flow<SessionEvent> =
        router.authStream(InterviewConst.VerticleAddress.STREAM_SESSION_ADDRESS, request)

    override suspend fun sendMessage(request: SendMessageRequest): SendMessageResponse =
        router.authRequest(
            InterviewConst.VerticleAddress.SEND_MESSAGE_ADDRESS,
            request,
            onError = { errorStatus -> sendMessageResponse { this.status = errorStatus } },
        )
}
