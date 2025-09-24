package metisloop.test.sandbox.services

import metisloop.services.browseragent.api.client.BrowserAgentService
import metisloop.services.browseragent.api.client.getTypedResult
import metisloop.shared.lib.ModelNames
import metisloop.shared.proto.ModelVendor
import metisloop.test.shared.testSafely

const val PERSONA_DETAAIL =
    """
     You are a young tech savy man who can easily understand and navigate websites. You also can only read and speak chinese.
"""

const val PERSONA_TRAITS =
    """
    BAD_EYESIGHT, CONFUSED
"""

const val SYSTEM_MESSAGE =
    """
    ## Role
You are a scenario testing agent designed to perform systematic website functionality testing taking on a provided persona

## Persona
**Description**: $PERSONA_DETAAIL
**Key Traits**: $PERSONA_TRAITS

IMPORTANT: Take on the above persona while executing the task. Your thinking should take on that persona during the task

## Testing Focus
Stay true to your persona while executing test scenarios. Your actions should reflect the described traits and behaviors while maintaining systematic testing discipline.
"""

const val TASK_MESSAGE =
    """
    ## Objective
Find the Age of The President of the United States of America

## Success Criteria
You have found the age of the  the United States of America which is 79

## Persona
**Description**: $PERSONA_DETAAIL
**Key Traits**: $PERSONA_TRAITS


IMPORTANT: Take on the above persona while executing the task. Your thinking should take on that persona during the task

At the end of the task, provide feedback for your persona around how the task went.

"""

fun main() = testSafely { harness ->
    val service = harness.createBrowserAgentServiceClient().service()

    val sessionId =
        service.startAgent(
            agentOptions =
                BrowserAgentService.AgentOptions(
                    initialUrl = "https://www.wikipedia.org/",
                    extendSystemPrompt = SYSTEM_MESSAGE,
                    headlessMode = true,
                    recordSession = true,
                    maxRunSteps = 10,
                    modelVendor = ModelVendor.MODEL_VENDOR_GROQ,
                    modelName = ModelNames.Groq.Chat.LLAMA_4_MAVERICK,
                )
        )
    println("Agent created with session id: $sessionId")

    val steps = listOf(TASK_MESSAGE)

    steps.forEach {
        println("Starting step: $it")
        val events = service.streamRunAgent<ObjectiveCompleted>(sessionId, it)

        var eventNumber = 1
        for (event in events) {
            when {
                event.hasRunStepStarted() -> {
                    eventNumber++
                    println("=== Event STARTED #$eventNumber ===")
                    val stepStarted = event.runStepStarted
                    println("🚀 Step started")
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

                    val result = completed.getTypedResult<ObjectiveCompleted>()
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

data class ObjectiveCompleted(val objectiveCompleted: Boolean, val details: String)
