package metisloop.workflows.flows.scenariorunner

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import metisloop.workflows.flows.scenariorunner.v1.*
import org.junit.jupiter.api.Test

class ObjectiveRunningFlagLifecycleTest {

    private val domain = ScenarioRunnerFlowDomain()

    @Test
    fun testDetailedObjectiveRunningLifecycleWithMultipleObjectives() {
        println("🔍 Testing objective running flag lifecycle with multiple objectives")

        var aggregate = domain.createEmptyAggregate()

        // === STEP 1: Initialize scenario ===
        println("\n1️⃣ SCENARIO STARTED")
        val scenarioStartedEvent = scenarioRunnerEvent {
            scenarioStarted = ScenarioRunnerEvent.ScenarioStarted.newBuilder()
                .addObjectives(ScenarioRunnerEvent.ScenarioObjective.newBuilder()
                    .setId("obj1")
                    .setGoal("First objective")
                    .setAssertion("Should complete first")
                    .build())
                .addObjectives(ScenarioRunnerEvent.ScenarioObjective.newBuilder()
                    .setId("obj2")
                    .setGoal("Second objective")
                    .setAssertion("Should complete second")
                    .build())
                .setPersona(ScenarioRunnerEvent.ScenarioPersona.newBuilder()
                    .setDescription("Test persona")
                    .build())
                .setInitialUrl("https://example.com")
                .build()
        }

        aggregate = domain.applyEvent(aggregate, scenarioStartedEvent)

        println("   📊 State: objectiveRunning=${aggregate.progressState.objectiveRunning}")
        println("   📊 State: currentObjectiveIndex=${aggregate.progressState.currentObjectiveIndex}")
        println("   📊 State: hasMoreObjectivesToProcess=${aggregate.hasMoreObjectivesToProcess()}")

        assertFalse(aggregate.progressState.objectiveRunning, "Should start with objectiveRunning = false")
        assertEquals(0, aggregate.progressState.currentObjectiveIndex)
        assertTrue(aggregate.hasMoreObjectivesToProcess())

        // === STEP 2: Start first objective ===
        println("\n2️⃣ FIRST OBJECTIVE STARTED")
        val obj1StartedEvent = scenarioRunnerEvent {
            objectiveStarted = ScenarioRunnerEventKt.objectiveStarted {
                objectiveId = "obj1"
                objectiveGoal = "First objective"
                objectiveAssertion = "Should complete first"
            }
        }

        aggregate = domain.applyEvent(aggregate, obj1StartedEvent)

        println("   📊 State: objectiveRunning=${aggregate.progressState.objectiveRunning}")
        println("   📊 State: isObjectiveRunning()=${aggregate.isObjectiveRunning()}")
        println("   📊 State: currentObjectiveIndex=${aggregate.progressState.currentObjectiveIndex}")

        assertTrue(aggregate.progressState.objectiveRunning, "After ObjectiveStarted, should be running")
        assertTrue(aggregate.isObjectiveRunning())
        assertTrue(aggregate.hasMoreObjectivesToProcess())

        // === STEP 3: Process some steps ===
        println("\n3️⃣ PROCESSING STEPS FOR FIRST OBJECTIVE")
        val step1StartedEvent = scenarioRunnerEvent {
            stepStarted = ScenarioRunnerEventKt.objectiveStepStarted {
                objectiveId = "obj1"
                stepNumber = 1
            }
        }

        aggregate = domain.applyEvent(aggregate, step1StartedEvent)

        println("   📊 State: objectiveRunning=${aggregate.progressState.objectiveRunning} (should remain true)")
        assertTrue(aggregate.progressState.objectiveRunning, "Step events should not change running state")

        val step1CompletedEvent = scenarioRunnerEvent {
            stepCompleted = ScenarioRunnerEventKt.objectiveStepCompleted {
                objectiveId = "obj1"
                stepNumber = 1
                successful = true
            }
        }

        aggregate = domain.applyEvent(aggregate, step1CompletedEvent)

        println("   📊 State: objectiveRunning=${aggregate.progressState.objectiveRunning} (should still be true)")
        assertTrue(aggregate.progressState.objectiveRunning, "Step completion should not change running state")

        // === STEP 4: Complete first objective ===
        println("\n4️⃣ FIRST OBJECTIVE COMPLETED")
        val obj1CompletedEvent = scenarioRunnerEvent {
            objectiveCompleted = ScenarioRunnerEventKt.objectiveCompleted {
                objectiveId = "obj1"
                objectiveGoal = "First objective"
                objectiveAssertion = "Should complete first"
                overallPassed = true
                totalSteps = 1
                passedSteps = 1
            }
        }

        aggregate = domain.applyEvent(aggregate, obj1CompletedEvent)

        println("   📊 State: objectiveRunning=${aggregate.progressState.objectiveRunning} (should be FALSE)")
        println("   📊 State: isObjectiveRunning()=${aggregate.isObjectiveRunning()}")
        println("   📊 State: currentObjectiveIndex=${aggregate.progressState.currentObjectiveIndex} (should be 1)")
        println("   📊 State: hasMoreObjectivesToProcess=${aggregate.hasMoreObjectivesToProcess()}")

        assertFalse(aggregate.progressState.objectiveRunning, "After ObjectiveCompleted, should not be running")
        assertFalse(aggregate.isObjectiveRunning())
        assertEquals(1, aggregate.progressState.currentObjectiveIndex, "Should move to next objective")
        assertTrue(aggregate.hasMoreObjectivesToProcess(), "Should still have second objective")

        // === STEP 5: Start second objective ===
        println("\n5️⃣ SECOND OBJECTIVE STARTED")
        val obj2StartedEvent = scenarioRunnerEvent {
            objectiveStarted = ScenarioRunnerEventKt.objectiveStarted {
                objectiveId = "obj2"
                objectiveGoal = "Second objective"
                objectiveAssertion = "Should complete second"
            }
        }

        aggregate = domain.applyEvent(aggregate, obj2StartedEvent)

        println("   📊 State: objectiveRunning=${aggregate.progressState.objectiveRunning} (should be TRUE again)")
        println("   📊 State: isObjectiveRunning()=${aggregate.isObjectiveRunning()}")

        assertTrue(aggregate.progressState.objectiveRunning, "Second objective should be running")
        assertTrue(aggregate.isObjectiveRunning())

        // === STEP 6: Complete second objective ===
        println("\n6️⃣ SECOND OBJECTIVE COMPLETED")
        val obj2CompletedEvent = scenarioRunnerEvent {
            objectiveCompleted = ScenarioRunnerEventKt.objectiveCompleted {
                objectiveId = "obj2"
                objectiveGoal = "Second objective"
                objectiveAssertion = "Should complete second"
                overallPassed = true
                totalSteps = 2
                passedSteps = 2
            }
        }

        aggregate = domain.applyEvent(aggregate, obj2CompletedEvent)

        println("   📊 State: objectiveRunning=${aggregate.progressState.objectiveRunning} (should be FALSE)")
        println("   📊 State: isObjectiveRunning()=${aggregate.isObjectiveRunning()}")
        println("   📊 State: currentObjectiveIndex=${aggregate.progressState.currentObjectiveIndex} (should be 2)")
        println("   📊 State: hasMoreObjectivesToProcess=${aggregate.hasMoreObjectivesToProcess()} (should be FALSE)")

        assertFalse(aggregate.progressState.objectiveRunning, "After final ObjectiveCompleted, should not be running")
        assertFalse(aggregate.isObjectiveRunning())
        assertEquals(2, aggregate.progressState.currentObjectiveIndex, "Should be at index 2")
        assertFalse(aggregate.hasMoreObjectivesToProcess(), "All objectives completed")

        println("\n✅ LIFECYCLE TEST COMPLETED SUCCESSFULLY")
        println("   🔄 Objective running flag correctly transitioned: false -> true -> false -> true -> false")
        println("   📈 Current objective index progressed: 0 -> 0 -> 0 -> 1 -> 1 -> 2")
    }

    @Test
    fun testWorkflowLoopTermination() {
        println("🔍 Testing that workflow loop would terminate correctly")

        var aggregate = domain.createEmptyAggregate()

        // Initialize with single objective
        val scenarioStartedEvent = scenarioRunnerEvent {
            scenarioStarted = ScenarioRunnerEvent.ScenarioStarted.newBuilder()
                .addObjectives(ScenarioRunnerEvent.ScenarioObjective.newBuilder()
                    .setId("obj1")
                    .setGoal("Single objective")
                    .setAssertion("Should complete")
                    .build())
                .setPersona(ScenarioRunnerEvent.ScenarioPersona.newBuilder()
                    .setDescription("Test persona")
                    .build())
                .setInitialUrl("https://example.com")
                .build()
        }

        aggregate = domain.applyEvent(aggregate, scenarioStartedEvent)

        println("   📊 Initial: hasMoreObjectivesToProcess=${aggregate.hasMoreObjectivesToProcess()}")
        println("   📊 Initial: isObjectiveRunning=${aggregate.isObjectiveRunning()}")

        // Workflow should enter objective loop: while(hasMoreObjectivesToProcess())
        assertTrue(aggregate.hasMoreObjectivesToProcess(), "Should enter objective loop")
        assertFalse(aggregate.isObjectiveRunning(), "Should not be running initially")

        // Start objective
        val objStartedEvent = scenarioRunnerEvent {
            objectiveStarted = ScenarioRunnerEventKt.objectiveStarted {
                objectiveId = "obj1"
                objectiveGoal = "Single objective"
                objectiveAssertion = "Should complete"
            }
        }

        aggregate = domain.applyEvent(aggregate, objStartedEvent)

        println("   📊 After start: isObjectiveRunning=${aggregate.isObjectiveRunning()}")

        // Workflow should enter step loop: while(isObjectiveRunning())
        assertTrue(aggregate.isObjectiveRunning(), "Should enter step processing loop")

        // Complete objective
        val objCompletedEvent = scenarioRunnerEvent {
            objectiveCompleted = ScenarioRunnerEventKt.objectiveCompleted {
                objectiveId = "obj1"
                objectiveGoal = "Single objective"
                objectiveAssertion = "Should complete"
                overallPassed = true
                totalSteps = 1
                passedSteps = 1
            }
        }

        aggregate = domain.applyEvent(aggregate, objCompletedEvent)

        println("   📊 After complete: isObjectiveRunning=${aggregate.isObjectiveRunning()}")
        println("   📊 After complete: hasMoreObjectivesToProcess=${aggregate.hasMoreObjectivesToProcess()}")

        // Both loops should terminate
        assertFalse(aggregate.isObjectiveRunning(), "Step loop should terminate")
        assertFalse(aggregate.hasMoreObjectivesToProcess(), "Objective loop should terminate")

        println("✅ WORKFLOW TERMINATION TEST PASSED")
        println("   🛑 Both workflow loops would terminate correctly")
    }
}