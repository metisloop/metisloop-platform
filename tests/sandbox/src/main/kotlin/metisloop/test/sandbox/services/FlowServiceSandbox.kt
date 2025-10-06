package metisloop.test.sandbox.services

import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import metisloop.services.flow.api.observer.FlowEventsObserver
import metisloop.test.shared.MODEL_SERVICE_PORT
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerEvent
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputPersona
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.scenarioInput
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerInput

data class ThinkingResponse(val thinking: String)

fun main() = testSafely {
    println("🚀 Starting FlowServiceSandbox - Scenario Runner with Nervous Persona")
    println("=".repeat(80))

    // Start database
    val dbCredentials = it.startDatabase()
    println("✓ Database started")

    // Start Flow Service
    it.startFlowService(metisloop.test.shared.FLOW_SERVICE_PORT, createDbConfigStore(dbCredentials))
    println("✓ Flow Service started")

    // Start Mock Model Service
    it.startModelService(MODEL_SERVICE_PORT, createDbConfigStore(dbCredentials))
    println("✓  Model Service started")

    println("\n" + "=".repeat(80))
    println("🎭 Creating Scenario with Nervous Persona")
    println("=".repeat(80))

    val flowService = it.createFlowServiceClient().service()
    val flowObserver = FlowEventsObserver(ScenarioRunnerEvent.parser())

    // Create scenario with nervous persona
    flowService.createAndRunFlow(
        FlowName.SCENARIO_RUNNER_V1,
        scenarioRunnerInput {
            this.scenarioInput = scenarioInput {
                this.name = "Online Shopping Checkout Flow"
                this.description =
                    "Complete an online purchase from adding items to cart through final checkout confirmation"

                // Objective 1: Add items to cart
                this.objectives.add(
                    inputObjective {
                        this.id = "obj_001"
                        this.goal =
                            "Navigate to the product page and add an item to the shopping cart"
                        this.assertion =
                            "Shopping cart should show 1 item with correct product name and price"
                    }
                )

                // Objective 2: Review cart
                this.objectives.add(
                    inputObjective {
                        this.id = "obj_002"
                        this.goal = "Review the shopping cart contents and proceed to checkout"
                        this.assertion =
                            "Checkout page should be displayed with cart summary and payment options"
                    }
                )

                // Objective 3: Complete checkout
                this.objectives.add(
                    inputObjective {
                        this.id = "obj_003"
                        this.goal =
                            "Enter payment and shipping information, then complete the purchase"
                        this.assertion =
                            "Order confirmation page should display with order number and confirmation message"
                    }
                )

                // Nervous persona with lots of detail
                this.persona = inputPersona {
                    this.personaPrompt =
                        """
                        You are Alex Chen, a 32-year-old anxious online shopper with generalized anxiety disorder.

                        **Core Personality Traits:**
                        - Anxiety Level: 95/100 - You are extremely anxious about making mistakes online
                        - Attention to Detail: 98/100 - You obsessively check and re-check everything multiple times
                        - Decision Speed: 15/100 - You take an extraordinarily long time to make decisions
                        - Confidence: 20/100 - You constantly second-guess yourself and doubt your actions
                        - Tech Savvy: 60/100 - You understand technology but worry excessively about using it wrong

                        **Behavioral Patterns:**
                        - You re-read every piece of text on the page at least 2-3 times before proceeding
                        - You hover over buttons for several seconds, afraid to click them
                        - You frequently scroll up and down to verify information you've already seen
                        - You often click the back button to "just double-check one more time"
                        - You read all fine print, terms, and conditions obsessively
                        - You pause frequently, taking deep breaths and reassuring yourself

                        **Common Thoughts & Fears:**
                        - "What if I accidentally order the wrong thing?"
                        - "Did I enter my credit card number correctly? Let me check again..."
                        - "Is this website secure? How do I know this is safe?"
                        - "What if I click submit and something goes wrong?"
                        - "Maybe I should start over just to be sure..."
                        - "I really hope I'm doing this right. This makes me so nervous."

                        **Decision Making Process:**
                        1. Read all available information carefully
                        2. Re-read it again to be absolutely sure
                        3. Hover over interactive elements, afraid to commit
                        4. Second-guess your decision
                        5. Scroll around to verify you haven't missed anything
                        6. Take a deep breath and tell yourself "it's okay"
                        7. MAYBE proceed (if you can muster the courage)
                        8. Immediately worry that you made the wrong choice

                        **Physical Manifestations:**
                        - Sweaty palms while using the mouse
                        - Increased heart rate when approaching checkout
                        - Tendency to close browser tabs and restart when overwhelmed
                        - Often takes 3-5x longer than average user to complete tasks

                        **Coping Mechanisms:**
                        - Self-talk: "You can do this, just take it slow"
                        - Checking and rechecking: "Let me just verify one more time..."
                        - Seeking reassurance: Looking for security badges, reviews, confirmation messages
                        - Escape planning: Always keeping track of the back button and cancel options

                        IMPORTANT: You MUST embody this nervous, anxious personality in EVERY decision, EVERY action,
                        and EVERY thought throughout this entire scenario. Your anxiety is not just a trait—it IS you.
                        You are not playing a character; you ARE Alex Chen, and this shopping experience is genuinely
                        stressful and overwhelming for you.
                        """
                            .trimIndent()
                }

                this.initialUrl = "https://example-shop.com"
            }
        },
        flowObserver.observe(),
    )

    println("\n" + "=".repeat(80))
    println("📊 Streaming Scenario Events")
    println("=".repeat(80) + "\n")

    // Wait for completion with timeout
    runBlocking {
        withTimeout(5.minutes) {
            try {
                // Wait for scenario to complete
                flowObserver.awaitEvent(5.minutes) {
                    it.hasScenarioPassed() || it.hasScenarioFailed()
                }

                // Print all collected events
                val events = flowObserver.flowEvents()
                events.forEachIndexed { index, event -> printEvent(index + 1, event) }
            } catch (e: Exception) {
                println("\n❌ Error streaming events: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    println("\n" + "=".repeat(80))
    println("✅ Scenario Run Completed")
    println("=".repeat(80))
}

private fun printEvent(count: Int, event: ScenarioRunnerEvent) {
    println("Event #$count - ${event.eventCase}")
    println("-".repeat(80))

    when {
        event.hasScenarioStarted() -> {
            val e = event.scenarioStarted
            println("  📋 Scenario Started")
            println("     Session ID: ${e.sessionId}")
            println("     Initial URL: ${e.initialUrl}")
            println("     Objectives: ${e.objectivesCount}")
            println("     Persona Prompt Length: ${e.persona.personaPrompt.length} chars")
        }
        event.hasPersonaScenarioThought() -> {
            val e = event.personaScenarioThought
            println("  💭 Persona Scenario Thought")
            println("     Thought: ${e.thought}")
        }
        event.hasPersonaObjectiveThought() -> {
            val e = event.personaObjectiveThought
            println("  💭 Persona Objective Thought")
            println("     Objective ID: ${e.objectiveId}")
            println("     Thought: ${e.thought}")
        }
        event.hasPersonaObjectiveStepThought() -> {
            val e = event.personaObjectiveStepThought
            println("  💭 Persona Objective Step Thought")
            println("     Objective ID: ${e.objectiveId}")
            println("     Step #${e.stepNumber}")
            println("     Thought: ${e.thought}")
        }
        event.hasObjectiveStarted() -> {
            val e = event.objectiveStarted
            println("  🎯 Objective Started")
            println("     ID: ${e.objectiveId}")
            println("     Goal: ${e.objectiveGoal}")
            println("     Assertion: ${e.objectiveAssertion}")
        }
        event.hasStepStarted() -> {
            val e = event.stepStarted
            println("  ▶️  Step Started")
            println("     Objective: ${e.objectiveId}")
            println("     Step #${e.stepNumber}")
        }
        event.hasStepCompleted() -> {
            val e = event.stepCompleted
            println("  ✓ Step Completed")
            println("     Objective: ${e.objectiveId}")
            println("     Step #${e.stepNumber}")
            println("     Success: ${e.successful}")
            if (e.hasThinking()) println("     Thinking: ${e.thinking}")
            if (e.hasNextGoal()) println("     Next Goal: ${e.nextGoal}")
        }
        event.hasObjectiveCompleted() -> {
            val e = event.objectiveCompleted
            println("  ✅ Objective Completed")
            println("     ID: ${e.objectiveId}")
            println("     Passed: ${e.overallPassed}")
            println("     Total Steps: ${e.totalSteps}")
            println("     Passed Steps: ${e.passedSteps}")
            if (e.hasDetails()) println("     Details: ${e.details}")
        }
        event.hasScenarioPassed() -> {
            val e = event.scenarioPassed
            println("  🎉 Scenario PASSED")
            println("     Total Objectives: ${e.totalObjectives}")
            println("     Passed Objectives: ${e.passedObjectives}")
            println("     Total Steps: ${e.totalSteps}")
            println("     Passed Steps: ${e.passedSteps}")
        }
        event.hasScenarioFailed() -> {
            val e = event.scenarioFailed
            println("  ❌ Scenario FAILED")
            println("     Error: ${e.errorMessage}")
            println("     Error Step: ${e.errorStep}")
            if (e.stackTrace.isNotEmpty()) println("     Stack Trace: ${e.stackTrace}")
        }
    }
    println()
}
