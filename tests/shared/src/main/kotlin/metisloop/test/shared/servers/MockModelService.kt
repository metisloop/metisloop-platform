package metisloop.test.shared.servers

import io.grpc.Server
import io.grpc.ServerBuilder
import java.lang.AutoCloseable
import metisloop.services.model.api.ChatGenerationRequest
import metisloop.services.model.api.ModelServiceGrpcKt
import metisloop.services.model.api.SubmitGenerationRequest
import metisloop.services.model.api.SubmitGenerationResponse
import metisloop.services.model.api.SubmitGenerationResponseKt.generationResponse
import metisloop.services.model.api.submitGenerationResponse
import metisloop.shared.lib.ext.successStatus
import org.slf4j.LoggerFactory

typealias ChatGenerator = (ChatGenerationRequest) -> SubmitGenerationResponse.ChatResponse

class MockModelServer(private val port: Int, private val response: ChatGenerator) : AutoCloseable {

    private val logger = LoggerFactory.getLogger(MockModelServer::class.java)

    private lateinit var server: Server

    fun start() {
        server = ServerBuilder.forPort(port).addService(MockService(response)).build().start()
        logger.info("Mock gRPC server started on port $port")
    }

    override fun close() {
        server.shutdown()
        server.awaitTermination()
    }
}

private class MockService(private val response: ChatGenerator) :
    ModelServiceGrpcKt.ModelServiceCoroutineImplBase() {
    override suspend fun submitGeneration(
        request: SubmitGenerationRequest
    ): SubmitGenerationResponse {
        println("Received request for: ${request.vendor} / ${request.model}")

        val response = response(request.chatRequest)

        // Always return a trivial response for mocking
        return submitGenerationResponse {
            this.status = successStatus()
            this.responses.add(generationResponse { this.chatResponse = response })
        }
    }
}

data class StepsResponse(val steps: List<Step>)

data class Step(val name: String, val description: String)
