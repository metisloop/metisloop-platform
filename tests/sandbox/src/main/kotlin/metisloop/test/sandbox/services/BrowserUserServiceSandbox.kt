package metisloop.test.sandbox.services

import metisloop.services.browseruse.api.client.BrowserUseService
import metisloop.services.browseruse.api.client.singleCredentials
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
                    initialUrl = "https://www.wikipedia.org/",
                    extendSystemPrompt = extendSystemPrompt,
                    headlessMode = false,
                    recordSession = true,
                ),
        )
    println("Agent created with session id: $sessionId")

    val steps =
        listOf(
            "Search for Selenium (software) using the search box and click the search button",
            "Scroll down the page to find the 'java' example",
        )

    steps.forEach {
        val runResult = service.runAgent<String>(sessionId, it)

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

data class ResultSummary(val description: String)
