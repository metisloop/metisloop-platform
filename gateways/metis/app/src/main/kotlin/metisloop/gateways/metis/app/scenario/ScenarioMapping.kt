package metisloop.gateways.metis.app.scenario

import metisloop.gateways.metis.api.CreateScenarioRequest as GatewayCreateRequest
import metisloop.gateways.metis.api.Scenario
import metisloop.gateways.metis.api.ScenarioRun
import metisloop.gateways.metis.api.ScenarioRunEvents
import metisloop.gateways.metis.api.StreamScenarioRunRequest
import metisloop.gateways.metis.api.scenario
import metisloop.gateways.metis.api.scenarioRun
import metisloop.gateways.metis.api.scenarioRunEvents
import metisloop.services.scenario.api.CreateScenarioRequest as ServiceCreateRequest
import metisloop.services.scenario.api.ListScenarioRunsRequest
import metisloop.services.scenario.api.Scenario as ServiceScenario
import metisloop.services.scenario.api.ScenarioRun as ServiceScenarioRun
import metisloop.services.scenario.api.ScenarioRunEvents as ServiceScenarioRunEvents
import metisloop.services.scenario.api.ScenarioType
import metisloop.services.scenario.api.StreamScenarioRunRequest as ServiceStreamRequest

fun asGatewayScenario(scenario: ServiceScenario) = scenario {
    this.id = scenario.id
    this.name = scenario.name
    this.description = scenario.description
    this.personaId = scenario.personaId
    this.scenarioType = asGatewayScenarioType(scenario.scenarioType)
    this.initialUrl = scenario.initialUrl
    this.objectives.addAll(scenario.objectivesList.map { asGatewayObjective(it) })
    this.createdAt = scenario.createdAt
    this.updatedAt = scenario.updatedAt
    if (scenario.hasLastRun()) {
        this.lastRun = asGatewayScenarioRun(scenario.lastRun)
    }
}

fun asGatewayScenarioRun(scenarioRun: ServiceScenarioRun) = scenarioRun {
    this.id = scenarioRun.id
    this.scenarioId = scenarioRun.scenarioId
    this.status = asGatewayRunStatus(scenarioRun.status)
    this.initialUrl = scenarioRun.initialUrl
    this.successful = scenarioRun.successful
    this.startedAt = scenarioRun.startedAt
    if (scenarioRun.hasCompletedAt()) {
        this.completedAt = scenarioRun.completedAt
    }
}

fun asGatewayObjective(objective: ServiceScenario.Objective) =
    Scenario.Objective.newBuilder()
        .setId(objective.id)
        .setGoal(objective.goal)
        .apply {
            if (objective.hasExpectation()) {
                setExpectation(objective.expectation)
            }
        }
        .build()

fun asServiceObjective(objective: GatewayCreateRequest.Objective) =
    ServiceCreateRequest.Objective.newBuilder()
        .setGoal(objective.goal)
        .apply {
            if (objective.hasExpectation()) {
                setExpectation(objective.expectation)
            }
        }
        .build()

fun asServiceCreateRequest(request: GatewayCreateRequest) =
    ServiceCreateRequest.newBuilder()
        .setName(request.name)
        .setDescription(request.description)
        .setPersonaId(request.personaId)
        .setScenarioType(asServiceScenarioType(request.scenarioType))
        .setInitialUrl(request.initialUrl)
        .addAllObjectives(request.objectivesList.map { asServiceObjective(it) })
        .build()

fun asGatewayScenarioType(scenarioType: ScenarioType) =
    when (scenarioType) {
        ScenarioType.SCENARIO_TYPE_UNSPECIFIED ->
            metisloop.gateways.metis.api.ScenarioType.SCENARIO_TYPE_UNSPECIFIED
        ScenarioType.SCENARIO_TYPE_EXPLORATORY ->
            metisloop.gateways.metis.api.ScenarioType.SCENARIO_TYPE_EXPLORATORY
        ScenarioType.SCENARIO_TYPE_REGRESSION ->
            metisloop.gateways.metis.api.ScenarioType.SCENARIO_TYPE_REGRESSION
        ScenarioType.UNRECOGNIZED -> metisloop.gateways.metis.api.ScenarioType.UNRECOGNIZED
    }

fun asServiceScenarioType(scenarioType: metisloop.gateways.metis.api.ScenarioType) =
    when (scenarioType) {
        metisloop.gateways.metis.api.ScenarioType.SCENARIO_TYPE_UNSPECIFIED ->
            ScenarioType.SCENARIO_TYPE_UNSPECIFIED
        metisloop.gateways.metis.api.ScenarioType.SCENARIO_TYPE_EXPLORATORY ->
            ScenarioType.SCENARIO_TYPE_EXPLORATORY
        metisloop.gateways.metis.api.ScenarioType.SCENARIO_TYPE_REGRESSION ->
            ScenarioType.SCENARIO_TYPE_REGRESSION
        metisloop.gateways.metis.api.ScenarioType.UNRECOGNIZED -> ScenarioType.UNRECOGNIZED
    }

fun asGatewayRunStatus(status: ServiceScenarioRun.RunStatus) =
    when (status) {
        ServiceScenarioRun.RunStatus.RUN_STATUS_UNSPECIFIED ->
            ScenarioRun.RunStatus.RUN_STATUS_UNSPECIFIED
        ServiceScenarioRun.RunStatus.RUN_STATUS_QUEUED -> ScenarioRun.RunStatus.RUN_STATUS_QUEUED
        ServiceScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS ->
            ScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS
        ServiceScenarioRun.RunStatus.RUN_STATUS_COMPLETED ->
            ScenarioRun.RunStatus.RUN_STATUS_COMPLETED
        ServiceScenarioRun.RunStatus.RUN_STATUS_FAILED -> ScenarioRun.RunStatus.RUN_STATUS_FAILED
        ServiceScenarioRun.RunStatus.UNRECOGNIZED -> ScenarioRun.RunStatus.UNRECOGNIZED
    }

fun asServiceFilter(filter: metisloop.gateways.metis.api.ListScenarioRunsRequest.Filter) =
    ListScenarioRunsRequest.Filter.newBuilder()
        .apply {
            if (filter.hasScenarioId()) {
                setScenarioId(filter.scenarioId)
            }
            if (filter.hasStartedAfter()) {
                setStartedAfter(filter.startedAfter)
            }
            if (filter.hasStartedBefore()) {
                setStartedBefore(filter.startedBefore)
            }
            if (filter.hasSuccessful()) {
                setSuccessful(filter.successful)
            }
        }
        .build()

fun asServiceStreamRequest(request: StreamScenarioRunRequest) =
    ServiceStreamRequest.newBuilder().setRunId(request.runId).build()

fun asGatewayEvent(event: ServiceScenarioRunEvents.ScenarioRunStarted) = scenarioRunEvents {
    this.scenarioRunStarted =
        ScenarioRunEvents.ScenarioRunStarted.newBuilder()
            .setRunId(event.runId)
            .setScenarioId(event.scenarioId)
            .setInitialUrl(event.initialUrl)
            .setStartedAt(event.startedAt)
            .build()
}

fun asGatewayEvent(event: ServiceScenarioRunEvents.ObjectiveStarted) = scenarioRunEvents {
    this.objectiveStarted =
        ScenarioRunEvents.ObjectiveStarted.newBuilder()
            .setObjectiveId(event.objectiveId)
            .setGoal(event.goal)
            .apply { if (event.hasAssertion()) setAssertion(event.assertion) }
            .setStartedAt(event.startedAt)
            .build()
}

fun asGatewayEvent(event: ServiceScenarioRunEvents.ObjectiveCompleted) = scenarioRunEvents {
    this.objectiveCompleted =
        ScenarioRunEvents.ObjectiveCompleted.newBuilder()
            .setObjectiveId(event.objectiveId)
            .setSuccessful(event.successful)
            .apply { if (event.hasErrorMessage()) setErrorMessage(event.errorMessage) }
            .setCompletedAt(event.completedAt)
            .build()
}

fun asGatewayEvent(event: ServiceScenarioRunEvents.StepGenerated) = scenarioRunEvents {
    this.stepGenerated =
        ScenarioRunEvents.StepGenerated.newBuilder()
            .setObjectiveId(event.objectiveId)
            .setStepNumber(event.stepNumber)
            .setDescription(event.description)
            .setGeneratedAt(event.generatedAt)
            .build()
}

fun asGatewayEvent(event: ServiceScenarioRunEvents.StepExecuted) = scenarioRunEvents {
    this.stepExecuted =
        ScenarioRunEvents.StepExecuted.newBuilder()
            .setObjectiveId(event.objectiveId)
            .setStepNumber(event.stepNumber)
            .setDescription(event.description)
            .setSuccessful(event.successful)
            .apply { if (event.hasErrorMessage()) setErrorMessage(event.errorMessage) }
            .setAssets(
                ScenarioRunEvents.StepExecuted.Assets.newBuilder()
                    .addAllScreenshotUrl(event.assets.screenshotUrlList)
                    .setHtmlSnapshotUrl(event.assets.htmlSnapshotUrl)
                    .setRecordingUrl(event.assets.recordingUrl)
                    .build()
            )
            .setExecutedAt(event.executedAt)
            .build()
}

fun asGatewayEvent(event: ServiceScenarioRunEvents.ScenarioRunCompleted) = scenarioRunEvents {
    this.scenarioRunCompleted =
        ScenarioRunEvents.ScenarioRunCompleted.newBuilder()
            .setRunId(event.runId)
            .setSuccessful(event.successful)
            .apply { if (event.hasErrorMessage()) setErrorMessage(event.errorMessage) }
            .setCompletedAt(event.completedAt)
            .build()
}

fun asGatewayScenarioRunEvents(serviceEvents: ServiceScenarioRunEvents) = scenarioRunEvents {
    when (serviceEvents.eventCase) {
        ServiceScenarioRunEvents.EventCase.SCENARIO_RUN_STARTED -> {
            val event = serviceEvents.scenarioRunStarted
            this.scenarioRunStarted =
                ScenarioRunEvents.ScenarioRunStarted.newBuilder()
                    .setRunId(event.runId)
                    .setScenarioId(event.scenarioId)
                    .setInitialUrl(event.initialUrl)
                    .setStartedAt(event.startedAt)
                    .build()
        }
        ServiceScenarioRunEvents.EventCase.OBJECTIVE_STARTED -> {
            val event = serviceEvents.objectiveStarted
            this.objectiveStarted =
                ScenarioRunEvents.ObjectiveStarted.newBuilder()
                    .setObjectiveId(event.objectiveId)
                    .setGoal(event.goal)
                    .apply { if (event.hasAssertion()) setAssertion(event.assertion) }
                    .setStartedAt(event.startedAt)
                    .build()
        }
        ServiceScenarioRunEvents.EventCase.OBJECTIVE_COMPLETED -> {
            val event = serviceEvents.objectiveCompleted
            this.objectiveCompleted =
                ScenarioRunEvents.ObjectiveCompleted.newBuilder()
                    .setObjectiveId(event.objectiveId)
                    .setSuccessful(event.successful)
                    .apply { if (event.hasErrorMessage()) setErrorMessage(event.errorMessage) }
                    .setCompletedAt(event.completedAt)
                    .build()
        }
        ServiceScenarioRunEvents.EventCase.STEP_GENERATED -> {
            val event = serviceEvents.stepGenerated
            this.stepGenerated =
                ScenarioRunEvents.StepGenerated.newBuilder()
                    .setObjectiveId(event.objectiveId)
                    .setStepNumber(event.stepNumber)
                    .setDescription(event.description)
                    .setGeneratedAt(event.generatedAt)
                    .build()
        }
        ServiceScenarioRunEvents.EventCase.STEP_EXECUTED -> {
            val event = serviceEvents.stepExecuted
            this.stepExecuted =
                ScenarioRunEvents.StepExecuted.newBuilder()
                    .setObjectiveId(event.objectiveId)
                    .setStepNumber(event.stepNumber)
                    .setDescription(event.description)
                    .setSuccessful(event.successful)
                    .apply { if (event.hasErrorMessage()) setErrorMessage(event.errorMessage) }
                    .setAssets(
                        ScenarioRunEvents.StepExecuted.Assets.newBuilder()
                            .addAllScreenshotUrl(event.assets.screenshotUrlList)
                            .setHtmlSnapshotUrl(event.assets.htmlSnapshotUrl)
                            .setRecordingUrl(event.assets.recordingUrl)
                            .build()
                    )
                    .setExecutedAt(event.executedAt)
                    .build()
        }
        ServiceScenarioRunEvents.EventCase.SCENARIO_RUN_COMPLETED -> {
            val event = serviceEvents.scenarioRunCompleted
            this.scenarioRunCompleted =
                ScenarioRunEvents.ScenarioRunCompleted.newBuilder()
                    .setRunId(event.runId)
                    .setSuccessful(event.successful)
                    .apply { if (event.hasErrorMessage()) setErrorMessage(event.errorMessage) }
                    .setCompletedAt(event.completedAt)
                    .build()
        }
        ServiceScenarioRunEvents.EventCase.EVENT_NOT_SET -> {
            // Empty event
        }
    }
}
