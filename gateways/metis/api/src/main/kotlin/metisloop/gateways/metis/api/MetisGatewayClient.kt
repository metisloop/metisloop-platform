package metisloop.gateways.metis.api

import io.grpc.stub.MetadataUtils.newAttachHeadersInterceptor
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.api.account.AccountGatewayGrpc
import metisloop.gateways.metis.api.interview.InterviewGatewayGrpc
import metisloop.gateways.metis.api.persona.PersonaGatewayGrpc
import metisloop.gateways.metis.api.persona.UpdatePersonaRequest
import metisloop.gateways.metis.api.persona.UpdatePersonaResponse
import metisloop.gateways.metis.api.scenario.ScenarioGatewayGrpc
import metisloop.shared.lib.SharedConst.AuthHeader
import metisloop.shared.lib.app.AppClient

class MetisGatewayClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject = config.getJsonObject("gateways").getJsonObject("metis")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private var basePersonaGateway: PersonaGatewayGrpc.PersonaGatewayBlockingStub =
        PersonaGatewayGrpc.newBlockingStub(channel)

    private var baseScenarioGateway: ScenarioGatewayGrpc.ScenarioGatewayBlockingStub =
        ScenarioGatewayGrpc.newBlockingStub(channel)

    private var baseAccountGateway: AccountGatewayGrpc.AccountGatewayBlockingStub =
        AccountGatewayGrpc.newBlockingStub(channel)

    private var baseInterviewGateway: InterviewGatewayGrpc.InterviewGatewayBlockingStub =
        InterviewGatewayGrpc.newBlockingStub(channel)

    private var asyncInterviewGateway: InterviewGatewayGrpc.InterviewGatewayStub =
        InterviewGatewayGrpc.newStub(channel)

    fun withUserId(userId: String): MetisGatewayClient {
        this.basePersonaGateway =
            basePersonaGateway.withInterceptors(
                newAttachHeadersInterceptor(createMetadata(AuthHeader.GATEWAY_USER_HEADER, userId))
            )
        this.baseScenarioGateway =
            baseScenarioGateway.withInterceptors(
                newAttachHeadersInterceptor(createMetadata(AuthHeader.GATEWAY_USER_HEADER, userId))
            )
        this.baseAccountGateway =
            baseAccountGateway.withInterceptors(
                newAttachHeadersInterceptor(createMetadata(AuthHeader.GATEWAY_USER_HEADER, userId))
            )
        this.baseInterviewGateway =
            baseInterviewGateway.withInterceptors(
                newAttachHeadersInterceptor(createMetadata(AuthHeader.GATEWAY_USER_HEADER, userId))
            )
        this.asyncInterviewGateway =
            asyncInterviewGateway.withInterceptors(
                newAttachHeadersInterceptor(createMetadata(AuthHeader.GATEWAY_USER_HEADER, userId))
            )
        return this
    }

    fun persona(): PersonaGatewayGrpc.PersonaGatewayBlockingStub = basePersonaGateway

    fun scenario(): ScenarioGatewayGrpc.ScenarioGatewayBlockingStub = baseScenarioGateway

    fun account(): AccountGatewayGrpc.AccountGatewayBlockingStub = baseAccountGateway

    fun interview(): InterviewGatewayGrpc.InterviewGatewayBlockingStub = baseInterviewGateway

    fun interviewAsync(): InterviewGatewayGrpc.InterviewGatewayStub = asyncInterviewGateway

    fun updatePersona(request: UpdatePersonaRequest): UpdatePersonaResponse =
        basePersonaGateway.updatePersona(request)
}
