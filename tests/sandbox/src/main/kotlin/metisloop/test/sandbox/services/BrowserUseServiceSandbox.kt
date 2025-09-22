package metisloop.test.sandbox.services

import metisloop.services.browseruse.api.client.BrowserUseService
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
                    headlessMode = false,
                    recordSession = true,
                    maxRunSteps = 5,
                    //                    modelVendor = ModelVendor.MODEL_VENDOR_OPENAI,
                    //                    modelName = ModelNames.OpenAI.Chat.GPT_5_MINI
                    modelVendor = ModelVendor.MODEL_VENDOR_GROQ,
                    modelName = ModelNames.Groq.Chat.LLAMA_4_MAVERICK,
                )
        )
    println("Agent created with session id: $sessionId")

    val steps = listOf("On hackernews show hn and give me the first  5 posts")

    steps.forEach {
        val runResult = service.runAgent<Posts>(sessionId, it)

        println("Step completed - Task completed: ${runResult.taskCompleted}")
        println("Run ID: ${runResult.runId}")
        val urls = runResult.stepHistory.stepsList.map { it.urlVisited }
        val thoughts = runResult.stepHistory.stepsList.map { it.thought }
        val screenshotUrls =
            runResult.stepHistory.stepsList.mapNotNull {
                if (it.hasScreenshotUrl()) it.screenshotUrl else null
            }
        println("URLs visited: $urls")
        println("Number of thoughts: ${thoughts.size}")
        println("Number of screenshot URLs: ${screenshotUrls.size}")
        println("Screenshot URLs: $screenshotUrls")
        println("GIF URL: ${runResult.stepHistory.gifUrl}")
        println("Result: ${runResult.result}")
    }

    println("Agent completed successfully")
    service.stopAgent(sessionId)

    Thread.sleep(5_000)
}

data class Post(
    val postTitle: String,
    val postUrl: String,
    val numComments: Int,
    val hoursSincePost: Double,
)

data class Posts(val posts: List<Post>)
