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
            
            SPEED OPTIMIZATION INSTRUCTIONS:
            - Be extremely concise and direct in your responses
            - Get to the goal as quickly as possible
            - Use multi-action sequences whenever possible to reduce steps
        """
            .trimIndent()
    val service = harness.createBrowserUseServiceClient().service()

    val sessionId =
        service.startAgent(
            agentOptions =
                BrowserUseService.AgentOptions(
                    initialUrl = "https://news.ycombinator.com/",
                    extendSystemPrompt = extendSystemPrompt,
                    headlessMode = true,
                    recordSession = true,
                    maxRunSteps = 5,
                    modelVendor = ModelVendor.MODEL_VENDOR_GROQ,
                    modelName = ModelNames.Groq.Chat.LLAMA_4_MAVERICK,
                )
        )
    println("Agent created with session id: $sessionId")

    val steps = listOf("On hackernews show hn and give me the first  5 posts")

    steps.forEach {
        println("Starting step: $it")
        val events = service.streamRunAgent<Posts>(sessionId, it)

        var eventNumber = 1
        for (event in events) {
            when {
                event.hasRunProgress() -> {
                    println("=== Event #$eventNumber ===")
                    val progress = event.runProgress
                    println("🌐 URL Visited: ${progress.urlVisited}")
                    if (progress.screenshotUrl.isNotEmpty()) {
                        println("📸 Screenshot URL: ${progress.screenshotUrl}")
                    }
                    if (progress.thinking.isNotEmpty()) {
                        println("💭 Thinking: ${progress.thinking}")
                    }
                    if (progress.previousGoalEvaluation.isNotEmpty()) {
                        println("📝 Previous Goal Evaluation: ${progress.previousGoalEvaluation}")
                    }
                    if (progress.memoryUpdate.isNotEmpty()) {
                        println("🧠 Memory Update: ${progress.memoryUpdate}")
                    }
                    if (progress.nextGoal.isNotEmpty()) {
                        println("🎯 Next Goal: ${progress.nextGoal}")
                    }
                    eventNumber++
                }
                event.hasRunCompleted() -> {
                    val completed = event.runCompleted
                    println("✅ Completed - Task completed: ${completed.taskCompleted}")

                    val result = completed.getTypedResult<Posts>()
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

data class Post(
    val postTitle: String,
    val postUrl: String,
    val numComments: String,
    val hoursSincePost: Double,
)

data class Posts(val posts: List<Post>)
