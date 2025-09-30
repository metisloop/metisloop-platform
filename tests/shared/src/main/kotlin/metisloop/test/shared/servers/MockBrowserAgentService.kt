package metisloop.test.shared.servers

import io.grpc.Server
import io.grpc.ServerBuilder
import java.lang.AutoCloseable
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import metisloop.services.browseragent.api.*
import metisloop.services.browseragent.api.AgentEventKt.agentRunFailed
import metisloop.services.browseragent.api.AgentEventKt.agentRunStepCompleted
import metisloop.services.browseragent.api.AgentEventKt.agentRunStepStarted
import metisloop.services.browseragent.api.agentEvent
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.ext.successStatus
import org.slf4j.LoggerFactory

typealias RunResultGenerator = () -> AgentEvent.AgentRunCompleted

typealias FailingStreamGenerator = () -> Unit

class MockBrowserAgentServer(
    private val port: Int,
    private val response: RunResultGenerator,
    private val failingStreamBehavior: FailingStreamGenerator? = null,
) : AutoCloseable {

    private val logger = LoggerFactory.getLogger(MockBrowserAgentServer::class.java)

    private lateinit var server: Server

    fun start() {
        server =
            ServerBuilder.forPort(port)
                .addService(MockBrowserAgentService(response, failingStreamBehavior))
                .build()
                .start()
        logger.info("Mock Browser Agent gRPC server started on port $port")
    }

    override fun close() {
        server.shutdown()
        server.awaitTermination()
    }
}

private class MockBrowserAgentService(
    private val result: RunResultGenerator,
    private val failingStreamBehavior: FailingStreamGenerator? = null,
) : AgentServiceGrpcKt.AgentServiceCoroutineImplBase() {

    private val logger = LoggerFactory.getLogger(MockBrowserAgentService::class.java)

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

        // Check if failing behavior is enabled
        if (failingStreamBehavior != null) {
            logger.info("Simulating stream run agent failure")

            // Emit the exact production error
            emit(
                agentEvent {
                    this.runFailed = agentRunFailed {
                        this.status =
                            internalErrorStatus(
                                "EventBus name must be a unique identifier string, got: Agent_0-8d08bf9dd944"
                            )
                    }
                }
            )
            return@flow
        }

        // Normal behavior - emit first step started event
        emit(agentEvent { this.runStepStarted = agentRunStepStarted {} })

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
        emit(agentEvent { this.runStepStarted = agentRunStepStarted {} })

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
