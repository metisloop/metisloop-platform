package metisloop.test.shared.servers

import io.grpc.Server
import io.grpc.ServerBuilder
import java.lang.AutoCloseable
import metisloop.services.model.api.ModelServiceGrpcKt
import metisloop.services.model.api.SubmitGenerationRequest
import metisloop.services.model.api.SubmitGenerationResponse
import metisloop.services.model.api.submitGenerationResponse
import metisloop.shared.proto.ext.successStatus
import org.slf4j.LoggerFactory

class MockModelServer(private val port: Int) : AutoCloseable {

    private val logger = LoggerFactory.getLogger(MockModelServer::class.java)

    private lateinit var server: Server

    fun start() {
        server = ServerBuilder.forPort(port).addService(MockService()).build().start()
        logger.info("Mock gRPC server started on port $port")
    }

    override fun close() {
        server.shutdown()
        server.awaitTermination()
    }
}

private class MockService : ModelServiceGrpcKt.ModelServiceCoroutineImplBase() {
    override suspend fun submitGeneration(
        request: SubmitGenerationRequest
    ): SubmitGenerationResponse {
        println("Received request: $request")

        // Always return a trivial response for mocking
        return submitGenerationResponse { this.status = successStatus() }
    }
}
