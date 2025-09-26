package metisloop.workflows.flows.scenariorunner

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import metisloop.workflows.flows.scenariorunner.v1.*
import org.junit.jupiter.api.Test

class ScenarioRunnerFlowDomainTest {

    private val domain = ScenarioRunnerFlowDomain()

    @Test
    fun testObjectiveRunningFlagLifecycle() {
        // Start with empty aggregate
        var aggregate = domain.createEmptyAggregate()

        // 1. Initialize scenario - should set objectiveRunning = false
        val scenarioStartedEvent = scenarioRunnerEvent {
            scenarioStarted = ScenarioRunnerEvent.ScenarioStarted.newBuilder()
                .addObjectives(ScenarioRunnerEvent.ScenarioObjective.newBuilder()
                    .setId("obj1")
                    .setGoal("Test objective")
                    .setAssertion("Should pass")
                    .build())
                .setPersona(ScenarioRunnerEvent.ScenarioPersona.newBuilder()
                    .setDescription("Test persona")
                    .build())
                .setInitialUrl("https://example.com")
                .build()
        }

        aggregate = domain.applyEvent(aggregate, scenarioStartedEvent)

        // Should initialize with objectiveRunning = false
        assertFalse(aggregate.progressState.objectiveRunning,
            "Initial state should have objectiveRunning = false")
        assertEquals(0, aggregate.progressState.currentObjectiveIndex,
            "Should start with currentObjectiveIndex = 0")

        // 2. Start objective - should set objectiveRunning = true
        val objectiveStartedEvent = scenarioRunnerEvent {
            objectiveStarted = ScenarioRunnerEventKt.objectiveStarted {
                objectiveId = "obj1"
                objectiveGoal = "Test objective"
                objectiveAssertion = "Should pass"
            }
        }

        aggregate = domain.applyEvent(aggregate, objectiveStartedEvent)

        assertTrue(aggregate.progressState.objectiveRunning,
            "After ObjectiveStarted, objectiveRunning should be true")

        // 3. Process some steps (should not affect objectiveRunning flag)
        val stepStartedEvent = scenarioRunnerEvent {
            stepStarted = ScenarioRunnerEventKt.objectiveStepStarted {
                objectiveId = "obj1"
                stepNumber = 1
            }
        }

        aggregate = domain.applyEvent(aggregate, stepStartedEvent)

        assertTrue(aggregate.progressState.objectiveRunning,
            "After StepStarted, objectiveRunning should remain true")

        val stepCompletedEvent = scenarioRunnerEvent {
            stepCompleted = ScenarioRunnerEventKt.objectiveStepCompleted {
                objectiveId = "obj1"
                stepNumber = 1
                successful = true
            }
        }

        aggregate = domain.applyEvent(aggregate, stepCompletedEvent)

        assertTrue(aggregate.progressState.objectiveRunning,
            "After StepCompleted, objectiveRunning should remain true")
        assertEquals(1, aggregate.progressState.currentStepIndex,
            "StepIndex should increment")

        // 4. Complete objective - should set objectiveRunning = false and increment currentObjectiveIndex
        val objectiveCompletedEvent = scenarioRunnerEvent {
            objectiveCompleted = ScenarioRunnerEventKt.objectiveCompleted {
                objectiveId = "obj1"
                objectiveGoal = "Test objective"
                objectiveAssertion = "Should pass"
                overallPassed = true
                totalSteps = 1
                passedSteps = 1
            }
        }

        aggregate = domain.applyEvent(aggregate, objectiveCompletedEvent)

        assertFalse(aggregate.progressState.objectiveRunning,
            "After ObjectiveCompleted, objectiveRunning should be false")
        assertEquals(1, aggregate.progressState.currentObjectiveIndex,
            "currentObjectiveIndex should increment to 1")
        assertEquals(0, aggregate.progressState.currentStepIndex,
            "currentStepIndex should reset to 0")

        // Verify aggregate extension functions work correctly
        assertFalse(aggregate.hasMoreObjectivesToProcess(),
            "hasMoreObjectivesToProcess should be false when currentObjectiveIndex >= totalObjectives (1 >= 1)")
        assertFalse(aggregate.isObjectiveRunning(),
            "isObjectiveRunning should return false when objectiveRunning = false")
    }

    @Test
    fun testMultipleObjectivesWorkflow() {
        var aggregate = domain.createEmptyAggregate()

        // Initialize with 2 objectives
        val scenarioStartedEvent = scenarioRunnerEvent {
            scenarioStarted = ScenarioRunnerEvent.ScenarioStarted.newBuilder()
                .addObjectives(ScenarioRunnerEvent.ScenarioObjective.newBuilder()
                    .setId("obj1")
                    .setGoal("First objective")
                    .setAssertion("Should pass")
                    .build())
                .addObjectives(ScenarioRunnerEvent.ScenarioObjective.newBuilder()
                    .setId("obj2")
                    .setGoal("Second objective")
                    .setAssertion("Should also pass")
                    .build())
                .setPersona(ScenarioRunnerEvent.ScenarioPersona.newBuilder()
                    .setDescription("Test persona")
                    .build())
                .setInitialUrl("https://example.com")
                .build()
        }

        aggregate = domain.applyEvent(aggregate, scenarioStartedEvent)
        assertEquals(2, aggregate.inputs.objectivesCount, "Should have 2 objectives")

        // First objective workflow
        val obj1Started = scenarioRunnerEvent {
            objectiveStarted = ScenarioRunnerEventKt.objectiveStarted {
                objectiveId = "obj1"
                objectiveGoal = "First objective"
                objectiveAssertion = "Should pass"
            }
        }
        aggregate = domain.applyEvent(aggregate, obj1Started)
        assertTrue(aggregate.isObjectiveRunning())
        assertTrue(aggregate.hasMoreObjectivesToProcess())

        val obj1Completed = scenarioRunnerEvent {
            objectiveCompleted = ScenarioRunnerEventKt.objectiveCompleted {
                objectiveId = "obj1"
                objectiveGoal = "First objective"
                objectiveAssertion = "Should pass"
                overallPassed = true
                totalSteps = 1
                passedSteps = 1
            }
        }
        aggregate = domain.applyEvent(aggregate, obj1Completed)
        assertFalse(aggregate.isObjectiveRunning())
        assertTrue(aggregate.hasMoreObjectivesToProcess()) // Still has obj2
        assertEquals(1, aggregate.progressState.currentObjectiveIndex)

        // Second objective workflow
        val obj2Started = scenarioRunnerEvent {
            objectiveStarted = ScenarioRunnerEventKt.objectiveStarted {
                objectiveId = "obj2"
                objectiveGoal = "Second objective"
                objectiveAssertion = "Should also pass"
            }
        }
        aggregate = domain.applyEvent(aggregate, obj2Started)
        assertTrue(aggregate.isObjectiveRunning())
        assertTrue(aggregate.hasMoreObjectivesToProcess())

        val obj2Completed = scenarioRunnerEvent {
            objectiveCompleted = ScenarioRunnerEventKt.objectiveCompleted {
                objectiveId = "obj2"
                objectiveGoal = "Second objective"
                objectiveAssertion = "Should also pass"
                overallPassed = true
                totalSteps = 2
                passedSteps = 2
            }
        }
        aggregate = domain.applyEvent(aggregate, obj2Completed)
        assertFalse(aggregate.isObjectiveRunning())
        assertFalse(aggregate.hasMoreObjectivesToProcess()) // All objectives completed
        assertEquals(2, aggregate.progressState.currentObjectiveIndex)
    }

    @Test
    fun testScenarioFailedClearsObjectiveRunning() {
        var aggregate = domain.createEmptyAggregate()

        // Initialize and start objective
        val scenarioStartedEvent = scenarioRunnerEvent {
            scenarioStarted = ScenarioRunnerEvent.ScenarioStarted.newBuilder()
                .addObjectives(ScenarioRunnerEvent.ScenarioObjective.newBuilder()
                    .setId("obj1")
                    .setGoal("Test objective")
                    .setAssertion("Should pass")
                    .build())
                .setPersona(ScenarioRunnerEvent.ScenarioPersona.newBuilder()
                    .setDescription("Test persona")
                    .build())
                .setInitialUrl("https://example.com")
                .build()
        }

        aggregate = domain.applyEvent(aggregate, scenarioStartedEvent)

        val objectiveStartedEvent = scenarioRunnerEvent {
            objectiveStarted = ScenarioRunnerEventKt.objectiveStarted {
                objectiveId = "obj1"
                objectiveGoal = "Test objective"
                objectiveAssertion = "Should pass"
            }
        }

        aggregate = domain.applyEvent(aggregate, objectiveStartedEvent)
        assertTrue(aggregate.progressState.objectiveRunning)

        // Scenario fails - should clear objective running
        val scenarioFailedEvent = scenarioRunnerEvent {
            scenarioFailed = ScenarioRunnerEventKt.scenarioFailed {
                errorMessage = "Test error"
                errorStep = "test-step"
                stackTrace = "Test stack trace"
            }
        }

        aggregate = domain.applyEvent(aggregate, scenarioFailedEvent)

        assertFalse(aggregate.progressState.objectiveRunning,
            "ScenarioFailed should clear objectiveRunning flag")
        assertTrue(aggregate.progressState.runnerComplete,
            "ScenarioFailed should mark runner as complete")
    }

    @Test
    fun testGetCurrentObjective() {
        var aggregate = domain.createEmptyAggregate()

        // Initialize with objectives
        val scenarioStartedEvent = scenarioRunnerEvent {
            scenarioStarted = ScenarioRunnerEvent.ScenarioStarted.newBuilder()
                .addObjectives(ScenarioRunnerEvent.ScenarioObjective.newBuilder()
                    .setId("obj1")
                    .setGoal("First objective")
                    .setAssertion("Should pass")
                    .build())
                .addObjectives(ScenarioRunnerEvent.ScenarioObjective.newBuilder()
                    .setId("obj2")
                    .setGoal("Second objective")
                    .setAssertion("Should also pass")
                    .build())
                .setPersona(ScenarioRunnerEvent.ScenarioPersona.newBuilder()
                    .setDescription("Test persona")
                    .build())
                .setInitialUrl("https://example.com")
                .build()
        }

        aggregate = domain.applyEvent(aggregate, scenarioStartedEvent)

        // Should get first objective
        val currentObj = aggregate.getCurrentObjective()
        assertEquals("obj1", currentObj?.id)
        assertEquals("First objective", currentObj?.goal)

        // Complete first objective and move to second
        val obj1Completed = scenarioRunnerEvent {
            objectiveCompleted = ScenarioRunnerEventKt.objectiveCompleted {
                objectiveId = "obj1"
                objectiveGoal = "First objective"
                objectiveAssertion = "Should pass"
                overallPassed = true
                totalSteps = 1
                passedSteps = 1
            }
        }
        aggregate = domain.applyEvent(aggregate, obj1Completed)

        // Should get second objective
        val currentObj2 = aggregate.getCurrentObjective()
        assertEquals("obj2", currentObj2?.id)
        assertEquals("Second objective", currentObj2?.goal)
    }
}