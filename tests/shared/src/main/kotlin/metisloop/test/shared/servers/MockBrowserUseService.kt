package metisloop.test.shared.servers

import io.grpc.Server
import io.grpc.ServerBuilder
import java.lang.AutoCloseable
import java.util.UUID
import metisloop.services.browseruse.api.*
import metisloop.services.browseruse.api.RunAgentResponseKt.StepHistoryKt.StepKt.outputs
import metisloop.services.browseruse.api.RunAgentResponseKt.StepHistoryKt.StepKt.thoughts
import metisloop.services.browseruse.api.RunAgentResponseKt.StepHistoryKt.step
import metisloop.services.browseruse.api.RunAgentResponseKt.stepHistory
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.ext.successStatus
import org.slf4j.LoggerFactory

typealias RunResultGenerator = () -> RunAgentResponse.RunResult

class MockBrowserUseServer(private val port: Int, private val response: RunResultGenerator) :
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

private class MockAgentService(private val result: RunResultGenerator) :
    AgentServiceGrpcKt.AgentServiceCoroutineImplBase() {

    private val logger = LoggerFactory.getLogger(MockAgentService::class.java)

    override suspend fun startAgent(request: StartAgentRequest): StartAgentResponse {
        val sessionId = UUID.randomUUID().toString()
        logger.info("Created browser agent with session ID: $sessionId")

        return startAgentResponse {
            this.status = successStatus()
            this.sessionId = sessionId
        }
    }

    override suspend fun runAgent(request: RunAgentRequest): RunAgentResponse {
        logger.info("Received run agent request for session: ${request.sessionId}")
        logger.info("Prompt: ${request.runPrompt}")
        val runId = createUUID()

        return runAgentResponse {
            this.status = successStatus()
            this.runId = runId
            this.result = result()
            this.stepHistory = stepHistory {
                this.steps.add(
                    step {
                        this.urlVisited = "https://example.com"
                        this.thoughts = thoughts {
                            this.thinking = "Thinking about the next action"
                            this.evaluationPreviousGoal = "Previous goal completed successfully"
                            this.memory = "Context from previous steps"
                            this.nextGoal = "Executing step: ${request.runPrompt}"
                        }
                        this.outputs = outputs {
                            this.thinking = "Analyzing the current state"
                            this.evaluationPreviousGoal = "Last action was successful"
                            this.memory = "my memory"
                            this.nextGoal = "Continue with the workflow"
                        }
                        this.action = "clicked button"
                        this.screenshotUrl = "https://example.com/screenshot.png"
                    }
                )
                this.gifUrl = "https://example.com/session.gif"
            }
        }
    }

    override suspend fun stopAgent(request: StopAgentRequest): StopAgentResponse {
        println("Stopped browser agent with session ID: ${request.sessionId}")

        return stopAgentResponse { this.status = successStatus() }
    }
}
