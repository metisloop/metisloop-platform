package metisloop.test.sandbox.services

import metisloop.services.browseruse.api.client.BrowserUseService
import metisloop.services.browseruse.api.client.getTypedResult
import metisloop.shared.lib.ModelNames
import metisloop.shared.proto.ModelVendor
import metisloop.test.shared.testSafely

fun main() = testSafely { harness ->
    val extendSystemPrompt =
        """
            You are a QA testing agent that will perform a series of steps to test the functionality of a website.
            
            🚨 CRITICAL LOOP PREVENTION RULES:

            1. NEVER repeat the same action more than 2 times. If scrolling/clicking doesn't work after 2 attempts, try a completely different approach.

            2. PROGRESS CHECK: After each action, verify you made meaningful progress. If no progress for 2 consecutive actions, STOP and change strategy.
        """
            .trimIndent()
    val service = harness.createBrowserUseServiceClient().service()

    val sessionId =
        service.startAgent(
            agentOptions =
                BrowserUseService.AgentOptions(
                    initialUrl = "https://www.wikipedia.org/",
                    extendSystemPrompt = extendSystemPrompt,
                    headlessMode = true,
                    recordSession = true,
                    maxRunSteps = 10,
                    modelVendor = ModelVendor.MODEL_VENDOR_GROQ,
                    modelName = ModelNames.Groq.Chat.LLAMA_4_MAVERICK,
                )
        )
    println("Agent created with session id: $sessionId")

    val steps =
        listOf("Search for the CEO of Microsoft.", "Now find the university this person attended")

    steps.forEach {
        println("Starting step: $it")
        val events = service.streamRunAgent<Result>(sessionId, it)

        var eventNumber = 1
        for (event in events) {
            when {
                event.hasRunStepStarted() -> {
                    eventNumber++
                    println("=== Event STARTED #$eventNumber ===")
                    val stepStarted = event.runStepStarted
                    println("📝 Task Description: ${stepStarted.taskDescription}")
                }

                event.hasRunStepCompleted() -> {
                    println("=== Event COMPLETED #$eventNumber ===")
                    val stepCompleted = event.runStepCompleted
                    println("🌐 URL Visited: ${stepCompleted.urlVisited}")
                    if (stepCompleted.screenshotUrl.isNotEmpty()) {
                        println("📸 Screenshot URL: ${stepCompleted.screenshotUrl}")
                    }
                    if (stepCompleted.thinking.isNotEmpty()) {
                        println("💭 Thinking: ${stepCompleted.thinking}")
                    }
                    if (stepCompleted.previousGoalEvaluation.isNotEmpty()) {
                        println(
                            "📝 Previous Goal Evaluation: ${stepCompleted.previousGoalEvaluation}"
                        )
                    }
                    if (stepCompleted.memoryUpdate.isNotEmpty()) {
                        println("🧠 Memory Update: ${stepCompleted.memoryUpdate}")
                    }
                    if (stepCompleted.nextGoal.isNotEmpty()) {
                        println("🎯 Next Goal: ${stepCompleted.nextGoal}")
                    }
                }
                event.hasRunCompleted() -> {
                    val completed = event.runCompleted
                    println("✅ Completed - Task completed: ${completed.taskCompleted}")

                    val result = completed.getTypedResult<Result>()
                    println("📊 Result: $result")

                    if (completed.hasGifUrl()) {
                        println("🎬 GIF URL: ${completed.gifUrl}")
                    }
                }
                event.hasRunFailed() -> {
                    println("❌ Failed: ${event.runFailed.status.errorMessage}")
                }
            }
        }
    }

    println("Agent completed successfully")
    service.stopAgent(sessionId)

    Thread.sleep(5_000)
}

data class Result(val result: String)
