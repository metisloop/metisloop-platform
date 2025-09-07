package metisloop.test.sandbox.shared

import com.google.protobuf.Message
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Scanner
import metisloop.services.flow.api.FlowRunEvent
import metisloop.services.flow.api.client.FlowService
import metisloop.shared.lib.verticle.observeSafely
import metisloop.test.shared.testSafely
import metisloop.workflow.domain.LifecycleEvent
import metisloop.workflow.flows.shared.FlowDomain
import org.slf4j.LoggerFactory

class FlowRunner(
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

    init {
        eventsFile.writeText("=== ${flowDomain.workflowName()} Events Log ===\n")
        println("📁 Logging events to: ${eventsFile.absolutePath}")
    }

    fun start() = testSafely {
        it.startFlowService()

        val flowService = it.createFlowServiceClient().service()

        val observer =
            observeSafely<FlowRunEvent>(
                onComplete = {
                    val message = "✅ Stream completed successfully."
                    println(message)
                    eventsFile.appendText("[${LocalDateTime.now()}] $message\n")
                },
                onError = {
                    val message = "❌ Error occurred: $it"
                    println(message)
                    eventsFile.appendText("[${LocalDateTime.now()}] $message\n")
                },
                onNext = { streamEvent ->
                    logEvent(streamEvent)
                    handleInput(streamEvent, flowService)
                },
            )

        val runId = flowService.createAndRunFlow(flowName, flowInput, observer)
        logger.info("\n\nSTARTED FLOW WITH RUN ID: $runId \n\n")
    }

    private fun handleInput(streamEvent: FlowRunEvent, flowService: FlowService) {
        if (streamEvent.hasLifecycleEvent()) {
            val event = streamEvent.lifecycleEvent
            if (event.hasNodeInputRequested()) {
                handleInputRequested(streamEvent.runId, event, flowService)
            }
        }
    }

    private fun logEvent(streamEvent: FlowRunEvent) {
        if (streamEvent.hasFlowEvent()) {
            val event = flowDomain.unpackEvent(streamEvent.flowEvent)
            logger.info(event.toString())
        }

        eventsFile.appendText("$streamEvent\n=====")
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
