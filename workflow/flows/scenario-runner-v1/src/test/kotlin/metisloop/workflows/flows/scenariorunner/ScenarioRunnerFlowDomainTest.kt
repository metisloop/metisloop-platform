package metisloop.workflows.flows.scenariorunner

import metisloop.workflows.flows.scenariorunner.v1.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ScenarioRunnerFlowDomainTest {

    private val domain = ScenarioRunnerFlowDomain()

    @Test
    fun `applyEvent - ScenarioStarted initializes aggregate with objectives and persona`() {
        val event = scenarioRunnerEvent {
            scenarioStarted =
                ScenarioRunnerEventKt.scenarioStarted {
                    objectives.add(
                        ScenarioRunnerEventKt.scenarioObjective {
                            this.id = "obj1"
                            this.goal = "Test Goal 1"
                            this.assertion = "Test Assertion 1"
                        }
                    )
                    objectives.add(
                        ScenarioRunnerEventKt.scenarioObjective {
                            this.id = "obj2"
                            this.goal = "Test Goal 2"
                            this.assertion = "Test Assertion 2"
                        }
                    )
                    this.persona =
                        ScenarioRunnerEventKt.scenarioPersona {
                            this.personaPrompt = "Test Persona"
                        }
                    this.initialUrl = "https://example.com"
                    this.sessionId = "session123"
                    this.name = "Test Scenario"
                    this.description = "Test Description"
                }
        }

        val aggregate = domain.applyEvent(domain.createEmptyAggregate(), event)

        assertEquals(2, aggregate.inputs.objectivesCount)
        assertEquals("obj1", aggregate.inputs.objectivesList[0].id)
        assertEquals("obj2", aggregate.inputs.objectivesList[1].id)
        assertEquals("Test Persona", aggregate.inputs.persona.personaPrompt)
        assertEquals("https://example.com", aggregate.inputs.initialUrl)
        assertEquals("session123", aggregate.progressState.browserSessionId)
        assertEquals(0, aggregate.progressState.currentObjectiveIndex)
        assertFalse(aggregate.progressState.runnerComplete)
    }

    @Test
    fun `applyEvent - ObjectiveStarted creates objective state and sets agentRunning to true`() {
        var aggregate = createAggregateWithScenarioStarted()

        val event = scenarioRunnerEvent {
            objectiveStarted =
                ScenarioRunnerEventKt.objectiveStarted {
                    objectiveId = "obj1"
                    objectiveGoal = "Test Goal 1"
                    objectiveAssertion = "Test Assertion 1"
                }
        }

        aggregate = domain.applyEvent(aggregate, event)

        assertEquals(1, aggregate.objectiveStatesCount)
        assertEquals("obj1", aggregate.objectiveStatesList[0].objectiveId)
        assertEquals("Test Goal 1", aggregate.objectiveStatesList[0].objectiveGoal)
        assertFalse(aggregate.objectiveStatesList[0].completed)
        assertFalse(aggregate.objectiveStatesList[0].passed)
        assertTrue(aggregate.progressState.agentRunning)
        assertFalse(aggregate.progressState.objectiveStepRunning)
    }

    @Test
    fun `applyEvent - ObjectiveStepStarted sets objectiveStepRunning to true`() {
        var aggregate = createAggregateWithObjectiveStarted()

        val event = scenarioRunnerEvent {
            stepStarted =
                ScenarioRunnerEventKt.objectiveStepStarted {
                    objectiveId = "obj1"
                    stepNumber = 1
                    currentUrl = "https://example.com/page1"
                    taskDescription = "Click the button"
                }
        }

        aggregate = domain.applyEvent(aggregate, event)

        assertTrue(aggregate.progressState.objectiveStepRunning)
        assertTrue(aggregate.progressState.agentRunning)
    }

    @Test
    fun `applyEvent - ObjectiveStepCompleted adds step to objective and sets objectiveStepRunning to false`() {
        var aggregate = createAggregateWithStepStarted()

        val event = scenarioRunnerEvent {
            stepCompleted =
                ScenarioRunnerEventKt.objectiveStepCompleted {
                    objectiveId = "obj1"
                    stepNumber = 1
                    successful = true
                    urlVisited = "https://example.com/page2"
                    screenshotUrl = "https://screenshots.example.com/1.png"
                    thinking = "I clicked the button"
                    previousGoalEvaluation = "Goal not yet met"
                    memoryUpdate = "Button was clicked"
                    nextGoal = "Continue to next step"
                }
        }

        aggregate = domain.applyEvent(aggregate, event)

        assertEquals(1, aggregate.objectiveStatesList[0].stepsCount)
        val step = aggregate.objectiveStatesList[0].stepsList[0]
        assertEquals(1, step.stepNumber)
        assertTrue(step.successful)
        assertEquals("https://example.com/page2", step.urlVisited)
        assertEquals("https://screenshots.example.com/1.png", step.screenshotUrl)
        assertEquals("I clicked the button", step.thinking)
        assertFalse(aggregate.progressState.objectiveStepRunning)
        assertTrue(aggregate.progressState.agentRunning)
        assertEquals(1, aggregate.progressState.currentStepIndex)
    }

    @Test
    fun `applyEvent - ObjectiveStepCompleted handles multiple steps`() {
        var aggregate = createAggregateWithStepStarted()

        // Complete first step
        val event1 = scenarioRunnerEvent {
            stepCompleted =
                ScenarioRunnerEventKt.objectiveStepCompleted {
                    objectiveId = "obj1"
                    stepNumber = 1
                    successful = true
                    urlVisited = "https://example.com/page1"
                }
        }
        aggregate = domain.applyEvent(aggregate, event1)

        // Start second step
        aggregate =
            aggregate.copy { progressState = progressState.copy { objectiveStepRunning = true } }

        // Complete second step
        val event2 = scenarioRunnerEvent {
            stepCompleted =
                ScenarioRunnerEventKt.objectiveStepCompleted {
                    objectiveId = "obj1"
                    stepNumber = 2
                    successful = true
                    urlVisited = "https://example.com/page2"
                }
        }
        aggregate = domain.applyEvent(aggregate, event2)

        assertEquals(2, aggregate.objectiveStatesList[0].stepsCount)
        assertEquals(1, aggregate.objectiveStatesList[0].stepsList[0].stepNumber)
        assertEquals(2, aggregate.objectiveStatesList[0].stepsList[1].stepNumber)
        assertEquals(2, aggregate.progressState.currentStepIndex)
        assertFalse(aggregate.progressState.objectiveStepRunning)
    }

    @Test
    fun `applyEvent - ObjectiveCompleted marks objective as completed and moves to next`() {
        var aggregate = createAggregateWithStepCompleted()

        val event = scenarioRunnerEvent {
            objectiveCompleted =
                ScenarioRunnerEventKt.objectiveCompleted {
                    objectiveId = "obj1"
                    objectiveGoal = "Test Goal 1"
                    objectiveAssertion = "Test Assertion 1"
                    overallPassed = true
                    totalSteps = 1
                    passedSteps = 1
                }
        }

        aggregate = domain.applyEvent(aggregate, event)

        assertTrue(aggregate.objectiveStatesList[0].completed)
        assertTrue(aggregate.objectiveStatesList[0].passed)
        assertEquals(1, aggregate.objectiveStatesList[0].totalStepsForObjective)
        assertEquals(1, aggregate.progressState.currentObjectiveIndex)
        assertEquals(0, aggregate.progressState.currentStepIndex)
        assertFalse(aggregate.progressState.agentRunning)
        assertFalse(aggregate.progressState.objectiveStepRunning)
    }

    @Test
    fun `applyEvent - PersonaThought events do not change aggregate state`() {
        val aggregate = createAggregateWithScenarioStarted()

        val scenarioThought = scenarioRunnerEvent {
            personaScenarioThought =
                ScenarioRunnerEventKt.personaScenarioThought {
                    thought = "I'm thinking about the scenario"
                }
        }

        val objectiveThought = scenarioRunnerEvent {
            personaObjectiveThought =
                ScenarioRunnerEventKt.personaObjectiveThought {
                    objectiveId = "obj1"
                    thought = "I'm thinking about the objective"
                }
        }

        val stepThought = scenarioRunnerEvent {
            personaObjectiveStepThought =
                ScenarioRunnerEventKt.personaObjectiveStepThought {
                    objectiveId = "obj1"
                    stepNumber = 1
                    thought = "I'm thinking about the step"
                }
        }

        val result1 = domain.applyEvent(aggregate, scenarioThought)
        val result2 = domain.applyEvent(aggregate, objectiveThought)
        val result3 = domain.applyEvent(aggregate, stepThought)

        assertEquals(aggregate, result1)
        assertEquals(aggregate, result2)
        assertEquals(aggregate, result3)
    }

    @Test
    fun `extension functions - hasMoreObjectivesToProcess returns true when objectives remain`() {
        val aggregate = createAggregateWithScenarioStarted()
        assertTrue(aggregate.hasMoreObjectivesToProcess())
    }

    @Test
    fun `extension functions - hasMoreObjectivesToProcess returns false when all objectives processed`() {
        var aggregate = createAggregateWithScenarioStarted()
        aggregate =
            aggregate.copy { progressState = progressState.copy { currentObjectiveIndex = 2 } }
        assertFalse(aggregate.hasMoreObjectivesToProcess())
    }

    @Test
    fun `extension functions - isCurrentObjectiveRunning returns true when agentRunning is true`() {
        val aggregate = createAggregateWithObjectiveStarted()
        assertTrue(aggregate.isCurrentObjectiveRunning())
    }

    @Test
    fun `extension functions - isCurrentObjectiveRunning returns false when agentRunning is false`() {
        val aggregate = createAggregateWithScenarioStarted()
        assertFalse(aggregate.isCurrentObjectiveRunning())
    }

    @Test
    fun `extension functions - isObjectiveStepRunning returns true when objectiveStepRunning is true`() {
        val aggregate = createAggregateWithStepStarted()
        assertTrue(aggregate.isObjectiveStepRunning())
    }

    @Test
    fun `extension functions - isObjectiveStepRunning returns false when objectiveStepRunning is false`() {
        val aggregate = createAggregateWithObjectiveStarted()
        assertFalse(aggregate.isObjectiveStepRunning())
    }

    @Test
    fun `extension functions - isObjectiveStepCompleted returns true when step exists and not running`() {
        val aggregate = createAggregateWithStepCompleted()
        assertTrue(aggregate.isObjectiveStepCompleted())
    }

    @Test
    fun `extension functions - isObjectiveStepCompleted returns false when step is running`() {
        val aggregate = createAggregateWithStepStarted()
        assertFalse(aggregate.isObjectiveStepCompleted())
    }

    @Test
    fun `extension functions - isObjectiveStepCompleted returns false when no steps exist`() {
        val aggregate = createAggregateWithObjectiveStarted()
        assertFalse(aggregate.isObjectiveStepCompleted())
    }

    @Test
    fun `extension functions - getCurrentObjective returns current objective`() {
        val aggregate = createAggregateWithScenarioStarted()
        val objective = aggregate.getCurrentObjective()
        assertNotNull(objective)
        assertEquals("obj1", objective?.id)
        assertEquals("Test Goal 1", objective?.goal)
    }

    @Test
    fun `extension functions - getCurrentObjective returns null when index out of bounds`() {
        var aggregate = createAggregateWithScenarioStarted()
        aggregate =
            aggregate.copy { progressState = progressState.copy { currentObjectiveIndex = 10 } }
        assertNull(aggregate.getCurrentObjective())
    }

    @Test
    fun `extension functions - allObjectivesPassed returns true when all objectives completed and passed`() {
        var aggregate = createAggregateWithScenarioStarted()

        // Complete first objective
        aggregate =
            aggregate.copy {
                objectiveStates.add(
                    ScenarioRunnerAggregateKt.objectiveState {
                        objectiveId = "obj1"
                        completed = true
                        passed = true
                    }
                )
                progressState = progressState.copy { currentObjectiveIndex = 1 }
            }

        // Complete second objective
        aggregate =
            aggregate.copy {
                objectiveStates.add(
                    ScenarioRunnerAggregateKt.objectiveState {
                        objectiveId = "obj2"
                        completed = true
                        passed = true
                    }
                )
                progressState = progressState.copy { currentObjectiveIndex = 2 }
            }

        assertTrue(aggregate.allObjectivesPassed())
    }

    @Test
    fun `extension functions - allObjectivesPassed returns false when not all objectives processed`() {
        val aggregate = createAggregateWithScenarioStarted()
        assertFalse(aggregate.allObjectivesPassed())
    }

    @Test
    fun `extension functions - allObjectivesPassed returns false when any objective failed`() {
        var aggregate = createAggregateWithScenarioStarted()

        // Complete first objective (passed)
        aggregate =
            aggregate.copy {
                objectiveStates.add(
                    ScenarioRunnerAggregateKt.objectiveState {
                        objectiveId = "obj1"
                        completed = true
                        passed = true
                    }
                )
                progressState = progressState.copy { currentObjectiveIndex = 1 }
            }

        // Complete second objective (failed)
        aggregate =
            aggregate.copy {
                objectiveStates.add(
                    ScenarioRunnerAggregateKt.objectiveState {
                        objectiveId = "obj2"
                        completed = true
                        passed = false
                    }
                )
                progressState = progressState.copy { currentObjectiveIndex = 2 }
            }

        assertFalse(aggregate.allObjectivesPassed())
    }

    @Test
    fun `extension functions - anyObjectiveFailed returns true when at least one objective failed`() {
        var aggregate = createAggregateWithScenarioStarted()
        aggregate =
            aggregate.copy {
                objectiveStates.add(
                    ScenarioRunnerAggregateKt.objectiveState {
                        objectiveId = "obj1"
                        completed = true
                        passed = false
                    }
                )
            }
        assertTrue(aggregate.anyObjectiveFailed())
    }

    @Test
    fun `extension functions - anyObjectiveFailed returns false when no objectives failed`() {
        var aggregate = createAggregateWithScenarioStarted()
        aggregate =
            aggregate.copy {
                objectiveStates.add(
                    ScenarioRunnerAggregateKt.objectiveState {
                        objectiveId = "obj1"
                        completed = true
                        passed = true
                    }
                )
            }
        assertFalse(aggregate.anyObjectiveFailed())
    }

    @Test
    fun `extension functions - hasFailedObjective delegates to anyObjectiveFailed`() {
        var aggregate = createAggregateWithScenarioStarted()
        aggregate =
            aggregate.copy {
                objectiveStates.add(
                    ScenarioRunnerAggregateKt.objectiveState {
                        objectiveId = "obj1"
                        completed = true
                        passed = false
                    }
                )
            }
        assertTrue(aggregate.hasFailedObjective())
        assertEquals(aggregate.anyObjectiveFailed(), aggregate.hasFailedObjective())
    }

    // === Test Helper Functions ===

    private fun createAggregateWithScenarioStarted(): ScenarioRunnerAggregate {
        val event = scenarioRunnerEvent {
            scenarioStarted =
                ScenarioRunnerEventKt.scenarioStarted {
                    objectives.add(
                        ScenarioRunnerEventKt.scenarioObjective {
                            this.id = "obj1"
                            this.goal = "Test Goal 1"
                            this.assertion = "Test Assertion 1"
                        }
                    )
                    objectives.add(
                        ScenarioRunnerEventKt.scenarioObjective {
                            this.id = "obj2"
                            this.goal = "Test Goal 2"
                            this.assertion = "Test Assertion 2"
                        }
                    )
                    this.persona =
                        ScenarioRunnerEventKt.scenarioPersona {
                            this.personaPrompt = "Test Persona"
                        }
                    this.initialUrl = "https://example.com"
                    this.sessionId = "session123"
                    this.name = "Test Scenario"
                    this.description = "Test Description"
                }
        }
        return domain.applyEvent(domain.createEmptyAggregate(), event)
    }

    private fun createAggregateWithObjectiveStarted(): ScenarioRunnerAggregate {
        var aggregate = createAggregateWithScenarioStarted()
        val event = scenarioRunnerEvent {
            objectiveStarted =
                ScenarioRunnerEventKt.objectiveStarted {
                    objectiveId = "obj1"
                    objectiveGoal = "Test Goal 1"
                    objectiveAssertion = "Test Assertion 1"
                }
        }
        return domain.applyEvent(aggregate, event)
    }

    private fun createAggregateWithStepStarted(): ScenarioRunnerAggregate {
        var aggregate = createAggregateWithObjectiveStarted()
        val event = scenarioRunnerEvent {
            stepStarted =
                ScenarioRunnerEventKt.objectiveStepStarted {
                    objectiveId = "obj1"
                    stepNumber = 1
                    currentUrl = "https://example.com/page1"
                    taskDescription = "Click the button"
                }
        }
        return domain.applyEvent(aggregate, event)
    }

    private fun createAggregateWithStepCompleted(): ScenarioRunnerAggregate {
        var aggregate = createAggregateWithStepStarted()
        val event = scenarioRunnerEvent {
            stepCompleted =
                ScenarioRunnerEventKt.objectiveStepCompleted {
                    objectiveId = "obj1"
                    stepNumber = 1
                    successful = true
                    urlVisited = "https://example.com/page1"
                }
        }
        return domain.applyEvent(aggregate, event)
    }
}
