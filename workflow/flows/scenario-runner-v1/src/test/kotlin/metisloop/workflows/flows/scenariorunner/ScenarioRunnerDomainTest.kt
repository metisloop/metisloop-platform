package metisloop.workflows.flows.scenariorunner

import metisloop.workflows.flows.scenariorunner.domain.ScenarioRunnerDomain
import metisloop.workflows.flows.scenariorunner.v1.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ScenarioRunnerDomainTest {

    private val domain = ScenarioRunnerDomain()

    // Test helper functions for creating events
    private fun createRegressionScenarioStartedEvent(): ScenarioRunnerEvent {
        return scenarioRunnerEvent {
            this.regressionScenarioStarted =
                ScenarioRunnerEvent.RegressionScenarioStarted.newBuilder()
                    .addObjectives(
                        ScenarioRunnerEvent.ScenarioObjective.newBuilder()
                            .setId("obj1")
                            .setGoal("Test login functionality")
                            .setAssertion("User should be logged in successfully")
                            .addSteps(
                                ScenarioRunnerEvent.Step.newBuilder()
                                    .setId("step1")
                                    .setName("Navigate to login")
                                    .setDescription("Navigate to the login page")
                                    .setStepNumber(1)
                                    .build()
                            )
                            .addSteps(
                                ScenarioRunnerEvent.Step.newBuilder()
                                    .setId("step2")
                                    .setName("Enter credentials")
                                    .setDescription("Enter username and password")
                                    .setStepNumber(2)
                                    .build()
                            )
                            .build()
                    )
                    .setPersona(
                        ScenarioRunnerEvent.ScenarioPersona.newBuilder()
                            .setDescription("Test user persona")
                            .addTraits("patient")
                            .addTraits("detail-oriented")
                            .build()
                    )
                    .setInitialUrl("https://example.com")
                    .build()
        }
    }

    private fun createExploratoryScenarioStartedEvent(): ScenarioRunnerEvent {
        return scenarioRunnerEvent {
            this.exploratoryScenarioStarted =
                ScenarioRunnerEvent.ExploratoryScenarioStarted.newBuilder()
                    .addObjectives(
                        ScenarioRunnerEvent.ScenarioObjective.newBuilder()
                            .setId("exp_obj1")
                            .setGoal("Explore user profile features")
                            .setAssertion("All profile features should be accessible")
                            .build()
                    )
                    .setPersona(
                        ScenarioRunnerEvent.ScenarioPersona.newBuilder()
                            .setDescription("Exploratory user persona")
                            .addTraits("curious")
                            .addTraits("thorough")
                            .build()
                    )
                    .setInitialUrl("https://example.com/profile")
                    .build()
        }
    }

    private fun createObjectiveStartedEvent(): ScenarioRunnerEvent {
        return scenarioRunnerEvent {
            this.objectiveStarted =
                ScenarioRunnerEvent.ObjectiveStarted.newBuilder()
                    .setObjectiveId("obj1")
                    .setObjectiveGoal("Test login functionality")
                    .setObjectiveAssertion("User should be logged in successfully")
                    .build()
        }
    }

    private fun createStepPreparedEvent(): ScenarioRunnerEvent {
        return scenarioRunnerEvent {
            this.stepPrepared =
                ScenarioRunnerEvent.StepPrepared.newBuilder()
                    .setObjectiveId("obj1")
                    .setStepId("step1")
                    .setStepNumber(1)
                    .setGeneratedStep(
                        ScenarioRunnerEvent.Step.newBuilder()
                            .setId("step1")
                            .setName("Navigate to login")
                            .setDescription("Navigate to the login page")
                            .setStepNumber(1)
                            .build()
                    )
                    .build()
        }
    }

    private fun createStepStartedEvent(): ScenarioRunnerEvent {
        return scenarioRunnerEvent {
            this.stepStarted =
                ScenarioRunnerEvent.StepStarted.newBuilder()
                    .setObjectiveId("obj1")
                    .setStepId("step1")
                    .setStepNumber(1)
                    .build()
        }
    }

    private fun createStepCompletedEvent(): ScenarioRunnerEvent {
        return scenarioRunnerEvent {
            this.stepCompleted =
                ScenarioRunnerEvent.StepCompleted.newBuilder()
                    .setObjectiveId("obj1")
                    .setStepId("step1")
                    .setStepNumber(1)
                    .setStepName("Navigate to login")
                    .setPassed(true)
                    .setDetails("Navigation completed successfully")
                    .setAssets(
                        ScenarioRunnerEvent.StepCompleted.StepAssets.newBuilder()
                            .addScreenshotUrls("https://example.com/screenshot1.png")
                            .setGifUrl("https://example.com/step1.gif")
                            .build()
                    )
                    .build()
        }
    }

    private fun createObjectiveCompletedEvent(): ScenarioRunnerEvent {
        return scenarioRunnerEvent {
            this.objectiveCompleted =
                ScenarioRunnerEvent.ObjectiveCompleted.newBuilder()
                    .setObjectiveId("obj1")
                    .setObjectiveGoal("Test login functionality")
                    .setObjectiveAssertion("User should be logged in successfully")
                    .setOverallPassed(true)
                    .setTotalSteps(2)
                    .setPassedSteps(2)
                    .build()
        }
    }

    private fun createBrowserAgentStartedEvent(): ScenarioRunnerEvent {
        return scenarioRunnerEvent {
            this.browserAgentStarted =
                ScenarioRunnerEvent.BrowserAgentStarted.newBuilder()
                    .setSessionId("session123")
                    .build()
        }
    }

    private fun createBrowserAgentStoppedEvent(): ScenarioRunnerEvent {
        return scenarioRunnerEvent {
            this.browserAgentStopped = ScenarioRunnerEvent.BrowserAgentStopped.newBuilder().build()
        }
    }

    private fun createBrowserAgentRunCompletedEvent(): ScenarioRunnerEvent {
        return scenarioRunnerEvent {
            this.browserAgentRunCompleted =
                ScenarioRunnerEvent.BrowserAgentRunCompleted.newBuilder()
                    .setRunId("run123")
                    .setTaskCompleted(true)
                    .setDetails("Browser task completed successfully")
                    .addBrowserHistory(
                        ScenarioRunnerEvent.BrowserAgentRunCompleted.BrowserHistory.newBuilder()
                            .setUrlVisited("https://example.com/login")
                            .setThought("I need to find the login form")
                            .setMemory("Login page loaded")
                            .setAction("click login button")
                            .setScreenshotUrl("https://example.com/browser_screenshot.png")
                            .build()
                    )
                    .setGifUrl("https://example.com/browser_run.gif")
                    .build()
        }
    }

    private fun createScenarioCompletedEvent(): ScenarioRunnerEvent {
        return scenarioRunnerEvent {
            this.scenarioCompleted =
                ScenarioRunnerEvent.ScenarioCompleted.newBuilder()
                    .setTotalObjectives(1)
                    .setPassedObjectives(1)
                    .setTotalSteps(2)
                    .setPassedSteps(2)
                    .setRunnerSuccessful(true)
                    .build()
        }
    }

    @Test
    fun `test applyEvent with RegressionScenarioStarted initializes aggregate correctly`() {
        val event = createRegressionScenarioStartedEvent()
        val emptyAggregate = domain.createEmptyAggregate()

        val result = domain.applyEvent(emptyAggregate, event)

        assertTrue(result.hasInputs())
        assertEquals(
            ScenarioRunnerAggregate.ScenarioInputs.ScenarioType.SCENARIO_TYPE_REGRESSION,
            result.inputs.type,
        )

        assertEquals(1, result.inputs.objectivesCount)

        val objective = result.inputs.getObjectives(0)
        assertEquals("obj1", objective.id)
        assertEquals("Test login functionality", objective.goal)
        assertEquals("User should be logged in successfully", objective.assertion)
        assertEquals(2, objective.stepsCount)

        val step1 = objective.getSteps(0)
        assertEquals("step1", step1.id)
        assertEquals("Navigate to login", step1.name)
        assertEquals("Navigate to the login page", step1.description)
        assertEquals(1, step1.stepNumber)

        val persona = result.inputs.persona
        assertEquals("Test user persona", persona.description)
        assertEquals(2, persona.traitsCount)
        assertTrue(persona.traitsList.contains("patient"))
        assertTrue(persona.traitsList.contains("detail-oriented"))

        assertEquals("https://example.com", result.inputs.initialUrl)

        assertTrue(result.hasProgressState())
        assertEquals(0, result.progressState.currentObjectiveIndex)
        assertEquals(0, result.progressState.currentStepIndex)
        assertFalse(result.progressState.runnerComplete)
    }

    @Test
    fun `test applyEvent with ExploratoryScenarioStarted initializes aggregate correctly`() {
        val event = createExploratoryScenarioStartedEvent()
        val emptyAggregate = domain.createEmptyAggregate()

        val result = domain.applyEvent(emptyAggregate, event)

        assertTrue(result.hasInputs())
        assertEquals(
            ScenarioRunnerAggregate.ScenarioInputs.ScenarioType.SCENARIO_TYPE_EXPLORATORY,
            result.inputs.type,
        )

        assertEquals(1, result.inputs.objectivesCount)

        val objective = result.inputs.getObjectives(0)
        assertEquals("exp_obj1", objective.id)
        assertEquals("Explore user profile features", objective.goal)
        assertEquals("All profile features should be accessible", objective.assertion)

        val persona = result.inputs.persona
        assertEquals("Exploratory user persona", persona.description)
        assertEquals(2, persona.traitsCount)
        assertTrue(persona.traitsList.contains("curious"))
        assertTrue(persona.traitsList.contains("thorough"))

        assertEquals("https://example.com/profile", result.inputs.initialUrl)

        assertTrue(result.hasProgressState())
        assertEquals(0, result.progressState.currentObjectiveIndex)
        assertEquals(0, result.progressState.currentStepIndex)
        assertFalse(result.progressState.runnerComplete)
    }

    @Test
    fun `test applyEvent with ObjectiveStarted does not change aggregate`() {
        val event = createObjectiveStartedEvent()
        val aggregate = domain.createEmptyAggregate()

        val result = domain.applyEvent(aggregate, event)

        assertEquals(aggregate, result)
    }

    @Test
    fun `test applyEvent with StepPrepared adds step to prepared steps`() {
        val event = createStepPreparedEvent()
        val aggregate = domain.createEmptyAggregate()

        val result = domain.applyEvent(aggregate, event)

        assertTrue(result.hasPreparedSteps())
        assertEquals(1, result.preparedSteps.stepsCount)

        val preparedStep = result.preparedSteps.getSteps(0)
        assertEquals("step1", preparedStep.id)
        assertEquals("Navigate to login", preparedStep.name)
        assertEquals("Navigate to the login page", preparedStep.description)
        assertEquals(1, preparedStep.stepNumber)
    }

    @Test
    fun `test applyEvent with StepPrepared adds multiple steps`() {
        val event1 = createStepPreparedEvent()
        val event2 = scenarioRunnerEvent {
            this.stepPrepared =
                ScenarioRunnerEvent.StepPrepared.newBuilder()
                    .setObjectiveId("obj1")
                    .setStepId("step2")
                    .setStepNumber(2)
                    .setGeneratedStep(
                        ScenarioRunnerEvent.Step.newBuilder()
                            .setId("step2")
                            .setName("Enter credentials")
                            .setDescription("Enter username and password")
                            .setStepNumber(2)
                            .build()
                    )
                    .build()
        }

        val aggregate = domain.createEmptyAggregate()
        val result1 = domain.applyEvent(aggregate, event1)
        val result2 = domain.applyEvent(result1, event2)

        assertTrue(result2.hasPreparedSteps())
        assertEquals(2, result2.preparedSteps.stepsCount)

        val step1 = result2.preparedSteps.getSteps(0)
        assertEquals("step1", step1.id)
        assertEquals(1, step1.stepNumber)

        val step2 = result2.preparedSteps.getSteps(1)
        assertEquals("step2", step2.id)
        assertEquals(2, step2.stepNumber)
    }

    @Test
    fun `test applyEvent with StepStarted does not change aggregate`() {
        val event = createStepStartedEvent()
        val aggregate = domain.createEmptyAggregate()

        val result = domain.applyEvent(aggregate, event)

        assertEquals(aggregate, result)
    }

    @Test
    fun `test applyEvent with StepCompleted increments step index`() {
        val event = createStepCompletedEvent()
        val aggregate = scenarioRunnerAggregate {
            this.progressState =
                ScenarioRunnerAggregateKt.progressState {
                    this.currentObjectiveIndex = 0
                    this.currentStepIndex = 0
                    this.runnerComplete = false
                }
        }

        val result = domain.applyEvent(aggregate, event)

        assertEquals(1, result.progressState.currentStepIndex)
        assertEquals(0, result.progressState.currentObjectiveIndex)
        assertFalse(result.progressState.runnerComplete)
    }

    @Test
    fun `test applyEvent with ObjectiveCompleted stores result and updates progress`() {
        val event = createObjectiveCompletedEvent()
        val aggregate = scenarioRunnerAggregate {
            this.progressState =
                ScenarioRunnerAggregateKt.progressState {
                    this.currentObjectiveIndex = 0
                    this.currentStepIndex = 2
                    this.runnerComplete = false
                }
            this.preparedSteps =
                ScenarioRunnerAggregateKt.preparedSteps {
                    this.steps.add(
                        ScenarioRunnerAggregateKt.PreparedStepsKt.preparedStep {
                            this.id = "step1"
                            this.name = "Test step"
                            this.description = "Test description"
                            this.stepNumber = 1
                        }
                    )
                }
        }

        val result = domain.applyEvent(aggregate, event)

        assertTrue(result.hasLastObjectiveResult())
        val objectiveResult = result.lastObjectiveResult
        assertEquals("obj1", objectiveResult.objectiveId)
        assertEquals("Test login functionality", objectiveResult.objectiveGoal)
        assertEquals("User should be logged in successfully", objectiveResult.objectiveAssertion)
        assertTrue(objectiveResult.completed)
        assertTrue(objectiveResult.passed)
        assertEquals(2, objectiveResult.totalStepsForObjective)

        assertEquals(1, result.progressState.currentObjectiveIndex)
        assertEquals(0, result.progressState.currentStepIndex)
        assertFalse(result.progressState.runnerComplete)

        assertFalse(result.hasPreparedSteps())
    }

    @Test
    fun `test applyEvent with BrowserAgentStarted sets session ID`() {
        val event = createBrowserAgentStartedEvent()
        val aggregate = scenarioRunnerAggregate {
            this.progressState =
                ScenarioRunnerAggregateKt.progressState {
                    this.currentObjectiveIndex = 0
                    this.currentStepIndex = 0
                    this.runnerComplete = false
                    this.browserSessionId = ""
                }
        }

        val result = domain.applyEvent(aggregate, event)

        assertEquals("session123", result.progressState.browserSessionId)
    }

    @Test
    fun `test applyEvent with BrowserAgentStopped clears session ID`() {
        val event = createBrowserAgentStoppedEvent()
        val aggregate = scenarioRunnerAggregate {
            this.progressState =
                ScenarioRunnerAggregateKt.progressState {
                    this.currentObjectiveIndex = 0
                    this.currentStepIndex = 0
                    this.runnerComplete = false
                    this.browserSessionId = "session123"
                }
        }

        val result = domain.applyEvent(aggregate, event)

        assertEquals("", result.progressState.browserSessionId)
    }

    @Test
    fun `test applyEvent with BrowserAgentRunCompleted stores browser results`() {
        val event = createBrowserAgentRunCompletedEvent()
        val aggregate = scenarioRunnerAggregate {
            this.progressState =
                ScenarioRunnerAggregateKt.progressState {
                    this.currentObjectiveIndex = 0
                    this.currentStepIndex = 0
                    this.runnerComplete = false
                }
        }

        val result = domain.applyEvent(aggregate, event)

        assertEquals("run123", result.progressState.lastBrowserRunId)
        assertTrue(result.progressState.lastTaskCompleted)

        assertTrue(result.hasLastBrowserAgentResult())
        val browserResult = result.lastBrowserAgentResult
        assertEquals(1, browserResult.browserStepHistoryCount)

        val browserStep = browserResult.getBrowserStepHistory(0)
        assertEquals("https://example.com/login", browserStep.urlVisited)
        assertEquals("I need to find the login form", browserStep.thought)
        assertEquals("Login page loaded", browserStep.memory)
        assertEquals("click login button", browserStep.action)
        assertEquals("https://example.com/browser_screenshot.png", browserStep.screenshotUrl)

        assertEquals("https://example.com/browser_run.gif", browserResult.lastGifUrl)
    }

    @Test
    fun `test applyEvent with ScenarioCompleted sets completion flag`() {
        val event = createScenarioCompletedEvent()
        val aggregate = scenarioRunnerAggregate {
            this.progressState =
                ScenarioRunnerAggregateKt.progressState {
                    this.currentObjectiveIndex = 1
                    this.currentStepIndex = 2
                    this.runnerComplete = false
                }
        }

        val result = domain.applyEvent(aggregate, event)

        assertTrue(result.progressState.runnerComplete)
        assertEquals(1, result.progressState.currentObjectiveIndex)
        assertEquals(2, result.progressState.currentStepIndex)
    }

    @Test
    fun `test applyEvent with unknown event returns original aggregate`() {
        val unknownEvent = scenarioRunnerEvent {}
        val aggregate = domain.createEmptyAggregate()

        val result = domain.applyEvent(aggregate, unknownEvent)

        assertEquals(aggregate, result)
    }

    @Test
    fun `test complex scenario flow through multiple events`() {
        var aggregate = domain.createEmptyAggregate()

        // Start with regression scenario
        aggregate = domain.applyEvent(aggregate, createRegressionScenarioStartedEvent())
        assertTrue(aggregate.hasInputs())
        assertEquals(
            ScenarioRunnerAggregate.ScenarioInputs.ScenarioType.SCENARIO_TYPE_REGRESSION,
            aggregate.inputs.type,
        )

        // Start objective
        aggregate = domain.applyEvent(aggregate, createObjectiveStartedEvent())

        // Prepare steps
        aggregate = domain.applyEvent(aggregate, createStepPreparedEvent())
        assertTrue(aggregate.hasPreparedSteps())
        assertEquals(1, aggregate.preparedSteps.stepsCount)

        // Start browser agent
        aggregate = domain.applyEvent(aggregate, createBrowserAgentStartedEvent())
        assertEquals("session123", aggregate.progressState.browserSessionId)

        // Complete browser run
        aggregate = domain.applyEvent(aggregate, createBrowserAgentRunCompletedEvent())
        assertTrue(aggregate.hasLastBrowserAgentResult())
        assertEquals("run123", aggregate.progressState.lastBrowserRunId)

        // Complete step
        aggregate = domain.applyEvent(aggregate, createStepCompletedEvent())
        assertEquals(1, aggregate.progressState.currentStepIndex)

        // Complete objective
        aggregate = domain.applyEvent(aggregate, createObjectiveCompletedEvent())
        assertTrue(aggregate.hasLastObjectiveResult())
        assertEquals(1, aggregate.progressState.currentObjectiveIndex)
        assertEquals(0, aggregate.progressState.currentStepIndex)
        assertFalse(aggregate.hasPreparedSteps())

        // Stop browser agent
        aggregate = domain.applyEvent(aggregate, createBrowserAgentStoppedEvent())
        assertEquals("", aggregate.progressState.browserSessionId)

        // Complete scenario
        aggregate = domain.applyEvent(aggregate, createScenarioCompletedEvent())
        assertTrue(aggregate.progressState.runnerComplete)
    }
}
