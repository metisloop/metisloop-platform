package metisloop.test.shared.servers

import io.grpc.Server
import io.grpc.ServerBuilder
import java.lang.AutoCloseable
import java.util.UUID
import metisloop.services.browseruse.api.*
import metisloop.shared.lib.ext.toJsonStruct
import metisloop.shared.proto.ext.successStatus
import org.slf4j.LoggerFactory

data class RunResult(val passed: Boolean, val details: String)

typealias AgentGenerator = (RunAgentRequest) -> RunResult

class MockBrowserUseServer(private val port: Int, private val response: AgentGenerator) :
    AutoCloseable {

    private val logger = LoggerFactory.getLogger(MockBrowserUseServer::class.java)

    private lateinit var server: Server

    fun start() {
        server = ServerBuilder.forPort(port).addService(MockAgentService(response)).build().start()
        logger.info("Mock Browser Use gRPC server started on port $port")
    }

    override fun close() {
        server.shutdown()
        server.awaitTermination()
    }
}

private class MockAgentService(private val response: AgentGenerator) :
    AgentServiceGrpcKt.AgentServiceCoroutineImplBase() {

    override suspend fun createAgent(request: CreateAgentRequest): CreateAgentResponse {
        val sessionId = UUID.randomUUID().toString()
        println("Created browser agent with session ID: $sessionId")

        return CreateAgentResponse.newBuilder()
            .setStatus(successStatus())
            .setSessionId(sessionId)
            .build()
    }

    override suspend fun runAgent(request: RunAgentRequest): RunAgentResponse {
        println("Received run agent request for session: ${request.sessionId}")
        println("Prompt: ${request.runPrompt}")

        val runResult = response(request)

        // Convert our RunResult data class to protobuf RunResult
        val protoRunResult =
            RunAgentResponse.RunResult.newBuilder()
                .setTaskCompleted(runResult.passed)
                .setJsonResponse(runResult.toJsonStruct())
                .build()

        val stepHistory =
            RunAgentResponse.StepHistory.newBuilder()
                .addSteps(
                    RunAgentResponse.StepHistory.Step.newBuilder()
                        .setUrlVisited("https://example.com")
                        .setThought("Executing step: ${request.runPrompt}")
                        .setMemory("Previous context")
                        .setAction("Performed requested action")
                        .setScreenshotUrl("https://example.com/screenshot.png")
                        .build()
                )
                .setGifUrl("https://example.com/session.gif")
                .build()

        return RunAgentResponse.newBuilder()
            .setStatus(successStatus())
            .setRunId(UUID.randomUUID().toString())
            .setResult(protoRunResult)
            .setStepHistory(stepHistory)
            .build()
    }

    override suspend fun stopAgent(request: StopAgentRequest): StopAgentResponse {
        println("Stopped browser agent with session ID: ${request.sessionId}")

        return StopAgentResponse.newBuilder().setStatus(successStatus()).build()
    }
}
