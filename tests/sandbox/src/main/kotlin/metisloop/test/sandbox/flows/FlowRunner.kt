package metisloop.test.sandbox.flows

import com.google.protobuf.Message
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.flow.api.client.FlowService
import metisloop.shared.lib.patterns.CancellableObserver
import metisloop.shared.lib.patterns.observeSafely
import metisloop.test.shared.TestHarness
import metisloop.test.shared.createDbConfigStore
import metisloop.workflow.domain.LifecycleEvent
import metisloop.workflow.flows.shared.FlowDomain
import org.slf4j.LoggerFactory

class FlowRunner(
    val harness: TestHarness,
    val flowName: String,
    val flowInput: Message,
    val flowDomain: FlowDomain<*, *, *>,
    val flowUserInput: ((String) -> Message)? = null,
) {
    private val timestamp =
        LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))
    private val eventsDir = File("events").apply { mkdirs() }
    private val eventsFile = File(eventsDir, "${flowDomain.workflowName()}-events-$timestamp.txt")

    private val logger = LoggerFactory.getLogger(this::class.java)

    private val workflowFinished = AtomicBoolean(false)
    private lateinit var observer: CancellableObserver<*, FlowRunEvent>

    init {
        eventsFile.writeText("=== ${flowDomain.workflowName()} Events Log ===\n")
        println("📁 Logging events to: ${eventsFile.absolutePath}")
    }

    suspend fun start() {

        val dbCredentials = harness.startDatabase()

        harness.startFlowService(
            metisloop.test.shared.FLOW_SERVICE_PORT,
            createDbConfigStore(dbCredentials),
        )

        harness.startModelService()

        harness.startMockBrowserUseService()

        val flowService = harness.createFlowServiceClient().service()

        observer =
            observeSafely(
                onNext = { streamEvent ->
                    logEvent(streamEvent)
                    handleInput(streamEvent, flowService)

                    if (streamEvent.hasLifecycleEvent()) {
                        val lifecycleEvent = streamEvent.lifecycleEvent
                        if (lifecycleEvent.hasFlowCompleted() || lifecycleEvent.hasFlowFailed()) {
                            workflowFinished.set(true)
                        }
                    }
                },
                onError = {
                    val message = "❌ Error occurred: $it"
                    println(message)
                    eventsFile.appendText("[${LocalDateTime.now()}] $message\n")
                    workflowFinished.set(true)
                },
                onComplete = {
                    val message = "✅ Stream completed successfully."
                    println(message)
                    eventsFile.appendText("[${LocalDateTime.now()}] $message\n")
                    workflowFinished.set(true)
                },
            )

        val runId = flowService.createAndRunFlow(flowName, flowInput, observer)
        logger.info("\n\nSTARTED FLOW WITH RUN ID: $runId \n\n")

        logger.info("Waiting for workflow to finish...")
        while (!workflowFinished.get()) {
            delay(500)
        }
        // observer.cancel()
        logger.info("Workflow Finished!")
    }

    private fun handleInput(streamEvent: FlowRunEvent, flowService: FlowService) {
        if (streamEvent.hasLifecycleEvent()) {
            val event = streamEvent.lifecycleEvent
            if (event.hasNodeInputRequested()) {
                handleInputRequested(streamEvent.metadata.runId, event, flowService)
            }
        }
    }

    private fun logEvent(streamEvent: FlowRunEvent) {
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss.SSS"))

        if (streamEvent.hasFlowEvent()) {
            val flowEvent = flowDomain.unpackEvent(streamEvent.flowEvent)
            eventsFile.appendText("[$timestamp] ===== Flow Event =====\n")
            eventsFile.appendText("$flowEvent\n")
            eventsFile.appendText("========================================\n\n")
        } else {
            eventsFile.appendText("[$timestamp] ===== Lifecycle Event =====\n")
            eventsFile.appendText("$streamEvent\n")
            eventsFile.appendText("========================================\n\n")
        }
    }

    private fun handleInputRequested(
        runId: String,
        event: LifecycleEvent,
        flowService: FlowService,
    ) {

        val inputRequest = event.nodeInputRequested
        val scanner = Scanner(System.`in`)
        inputRequest.flowEventsList.map { flowDomain.unpackEvent(it) }.forEach { print(it) }

        logger.info("Please enter your response: ")

        Thread {
                val userInput = scanner.nextLine()
                logger.info("📝 Received input: '$userInput'")

                flowService.submitInput(runId, inputRequest.inputId, flowUserInput!!(userInput))

                logger.info("✅ Response submitted to workflow")
            }
            .start()
    }
}
