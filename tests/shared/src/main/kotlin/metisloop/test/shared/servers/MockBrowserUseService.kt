package metisloop.test.shared.servers

import io.grpc.Server
import io.grpc.ServerBuilder
import java.lang.AutoCloseable
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import metisloop.services.browseruse.api.*
import metisloop.services.browseruse.api.AgentEventKt.agentRunStepCompleted
import metisloop.services.browseruse.api.AgentEventKt.agentRunStepStarted
import metisloop.services.browseruse.api.agentEvent
import metisloop.shared.lib.ext.successStatus
import org.slf4j.LoggerFactory

typealias RunResultGenerator = () -> AgentEvent.AgentRunCompleted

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

    override fun streamRunAgent(request: RunAgentRequest): Flow<AgentEvent> = flow {
        logger.info("Received stream run agent request for session: ${request.sessionId}")
        logger.info("Prompt: ${request.runPrompt}")

        // Emit first step started event
        emit(
            agentEvent {
                this.runStepStarted = agentRunStepStarted {
                    this.taskDescription = "Step 1: Initial navigation and analysis"
                }
            }
        )

        kotlinx.coroutines.delay(100) // Small delay to simulate realistic timing

        // Emit first step completed event
        emit(
            agentEvent {
                this.runStepCompleted = agentRunStepCompleted {
                    this.urlVisited = "https://example.com"
                    this.screenshotUrl = "https://example.com/screenshot-step1.png"
                    this.thinking =
                        "Analyzing the page structure and identifying interactive elements"
                    this.previousGoalEvaluation = "Successfully navigated to the target page"
                    this.memoryUpdate = "Page loaded with login form visible"
                    this.nextGoal = "Locate and interact with form elements"
                }
            }
        )

        kotlinx.coroutines.delay(100) // Small delay to simulate realistic timing

        // Emit second step started event
        emit(
            agentEvent {
                this.runStepStarted = agentRunStepStarted {
                    this.taskDescription = "Step 2: Interacting with form elements"
                }
            }
        )

        kotlinx.coroutines.delay(100) // Small delay to simulate realistic timing

        // Emit second step completed event
        emit(
            agentEvent {
                this.runStepCompleted = agentRunStepCompleted {
                    this.urlVisited = "https://example.com/dashboard"
                    this.screenshotUrl = "https://example.com/screenshot-step2.png"
                    this.thinking =
                        "Successfully completed form interaction and reached target state"
                    this.previousGoalEvaluation = "Form elements were successfully manipulated"
                    this.memoryUpdate = "User action completed, objective achieved"
                    this.nextGoal = "Task completed successfully"
                }
            }
        )

        kotlinx.coroutines.delay(50) // Small delay before completion

        // Emit completion event
        emit(agentEvent { this.runCompleted = result() })
    }

    override suspend fun stopAgent(request: StopAgentRequest): StopAgentResponse {
        println("Stopped browser agent with session ID: ${request.sessionId}")

        return stopAgentResponse { this.status = successStatus() }
    }
}
