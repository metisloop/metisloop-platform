package metisloop.gateways.metis.app.api.interview

import kotlinx.coroutines.flow.Flow
import metisloop.gateways.metis.api.interview.AddPersonaRequest
import metisloop.gateways.metis.api.interview.AddPersonaResponse
import metisloop.gateways.metis.api.interview.CreateSessionRequest
import metisloop.gateways.metis.api.interview.CreateSessionResponse
import metisloop.gateways.metis.api.interview.GetSessionRequest
import metisloop.gateways.metis.api.interview.GetSessionResponse
import metisloop.gateways.metis.api.interview.InterviewGatewayGrpcKt
import metisloop.gateways.metis.api.interview.RemovePersonaRequest
import metisloop.gateways.metis.api.interview.RemovePersonaResponse
import metisloop.gateways.metis.api.interview.SendMessageRequest
import metisloop.gateways.metis.api.interview.SendMessageResponse
import metisloop.gateways.metis.api.interview.SessionEvent
import metisloop.gateways.metis.api.interview.StreamSessionRequest
import metisloop.gateways.metis.api.interview.addPersonaResponse
import metisloop.gateways.metis.api.interview.createSessionResponse
import metisloop.gateways.metis.api.interview.getSessionResponse
import metisloop.gateways.metis.api.interview.removePersonaResponse
import metisloop.gateways.metis.api.interview.sendMessageResponse
import metisloop.gateways.metis.app.MetisConst
import metisloop.shared.lib.service.ServiceRouter

class InterviewGateway(private val router: ServiceRouter) :
    InterviewGatewayGrpcKt.InterviewGatewayCoroutineImplBase() {

    private val createSessionAddress = MetisConst.InterviewAddress.CREATE_SESSION_ADDRESS
    private val getSessionAddress = MetisConst.InterviewAddress.GET_SESSION_ADDRESS
    private val addPersonaAddress = MetisConst.InterviewAddress.ADD_PERSONA_ADDRESS
    private val removePersonaAddress = MetisConst.InterviewAddress.REMOVE_PERSONA_ADDRESS
    private val streamSessionAddress = MetisConst.InterviewAddress.STREAM_SESSION_ADDRESS
    private val sendMessageAddress = MetisConst.InterviewAddress.SEND_MESSAGE_ADDRESS

    override suspend fun createSession(request: CreateSessionRequest): CreateSessionResponse =
        router.authRequest(
            createSessionAddress,
            request,
            onError = { errorStatus -> createSessionResponse { this.status = errorStatus } },
        )

    override suspend fun getSession(request: GetSessionRequest): GetSessionResponse =
        router.authRequest(
            getSessionAddress,
            request,
            onError = { errorStatus -> getSessionResponse { this.status = errorStatus } },
        )

    override suspend fun addPersona(request: AddPersonaRequest): AddPersonaResponse =
        router.authRequest(
            addPersonaAddress,
            request,
            onError = { errorStatus -> addPersonaResponse { this.status = errorStatus } },
        )

    override suspend fun removePersona(request: RemovePersonaRequest): RemovePersonaResponse =
        router.authRequest(
            removePersonaAddress,
            request,
            onError = { errorStatus -> removePersonaResponse { this.status = errorStatus } },
        )

    override fun streamSession(request: StreamSessionRequest): Flow<SessionEvent> =
        router.authStream(targetAddress = streamSessionAddress, request = request)

    override suspend fun sendMessage(request: SendMessageRequest): SendMessageResponse =
        router.authRequest(
            sendMessageAddress,
            request,
            onError = { errorStatus -> sendMessageResponse { this.status = errorStatus } },
        )
}
