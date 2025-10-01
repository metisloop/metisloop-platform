package metisloop.services.interview.api

import io.grpc.stub.StreamObserver
import io.vertx.core.MultiMap
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.shared.lib.app.AppClient

class InterviewServiceClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject =
        config.getJsonObject("services").getJsonObject("interview")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private val interviewService: InterviewServiceGrpc.InterviewServiceBlockingStub =
        InterviewServiceGrpc.newBlockingStub(channel)

    private val interviewStreamService: InterviewServiceGrpc.InterviewServiceStub =
        InterviewServiceGrpc.newStub(channel)

    fun createSession(busHeaders: MultiMap, request: CreateSessionRequest): CreateSessionResponse =
        withBlockingRetry {
            withHeaders(interviewService, busHeaders).createSession(request)
        }

    fun getSession(busHeaders: MultiMap, request: GetSessionRequest): GetSessionResponse =
        withBlockingRetry {
            withHeaders(interviewService, busHeaders).getSession(request)
        }

    fun addPersona(busHeaders: MultiMap, request: AddPersonaRequest): AddPersonaResponse =
        withBlockingRetry {
            withHeaders(interviewService, busHeaders).addPersona(request)
        }

    fun removePersona(busHeaders: MultiMap, request: RemovePersonaRequest): RemovePersonaResponse =
        withBlockingRetry {
            withHeaders(interviewService, busHeaders).removePersona(request)
        }

    fun streamSession(
        busHeaders: MultiMap,
        request: StreamSessionRequest,
        observer: StreamObserver<SessionEvent>,
    ) = withBlockingRetry {
        withHeaders(interviewStreamService, busHeaders).streamSession(request, observer)
    }

    fun sendMessage(busHeaders: MultiMap, request: SendMessageRequest): SendMessageResponse =
        withBlockingRetry {
            withHeaders(interviewService, busHeaders).sendMessage(request)
        }

    fun service() = InterviewService(this)
}
