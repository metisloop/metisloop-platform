package metisloop.gateways.metis.app.api.scenario

import metisloop.gateways.metis.api.CreateScenarioRequest as GatewayCreateRequest
import metisloop.gateways.metis.api.ListScenarioRunsRequest
import metisloop.gateways.metis.api.Scenario
import metisloop.gateways.metis.api.ScenarioRun
import metisloop.gateways.metis.api.ScenarioRunEventKt.StepExecutedKt.assets
import metisloop.gateways.metis.api.ScenarioRunEventKt.objectiveCompleted
import metisloop.gateways.metis.api.ScenarioRunEventKt.objectiveStarted
import metisloop.gateways.metis.api.ScenarioRunEventKt.scenarioRunCompleted
import metisloop.gateways.metis.api.ScenarioRunEventKt.scenarioRunStarted
import metisloop.gateways.metis.api.ScenarioRunEventKt.stepExecuted
import metisloop.gateways.metis.api.ScenarioRunEventKt.stepGenerated
import metisloop.gateways.metis.api.ScenarioRunEventKt.stepStarted
import metisloop.gateways.metis.api.StreamScenarioRunRequest
import metisloop.gateways.metis.api.scenario
import metisloop.gateways.metis.api.scenarioRun
import metisloop.gateways.metis.api.scenarioRunEvent
import metisloop.services.scenario.api.CreateScenarioRequest as ServiceCreateRequest
import metisloop.services.scenario.api.ListScenarioRunsRequestKt.filter
import metisloop.services.scenario.api.Scenario as ServiceScenario
import metisloop.services.scenario.api.ScenarioRun as ServiceScenarioRun
import metisloop.services.scenario.api.ScenarioRunEvent as ServiceScenarioRunEvents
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

fun asServiceFilter(filter: ListScenarioRunsRequest.Filter) = filter {
    if (filter.hasScenarioId()) {
        this.scenarioId = filter.scenarioId
    }
}

fun asServiceStreamRequest(request: StreamScenarioRunRequest) =
    ServiceStreamRequest.newBuilder().setRunId(request.runId).build()

fun asGatewayEvent(event: ServiceScenarioRunEvents.ScenarioRunStarted) = scenarioRunEvent {
    this.scenarioRunStarted = scenarioRunStarted {
        runId = event.runId
        scenarioId = event.scenarioId
        initialUrl = event.initialUrl
        startedAt = event.startedAt
    }
}

fun asGatewayEvent(event: ServiceScenarioRunEvents.ObjectiveStarted) = scenarioRunEvent {
    this.objectiveStarted = objectiveStarted {
        objectiveId = event.objectiveId
        goal = event.goal
        if (event.hasAssertion()) {
            assertion = event.assertion
        }
        startedAt = event.startedAt
    }
}

fun asGatewayEvent(event: ServiceScenarioRunEvents.ObjectiveCompleted) = scenarioRunEvent {
    this.objectiveCompleted = objectiveCompleted {
        objectiveId = event.objectiveId
        successful = event.successful
        if (event.hasErrorMessage()) {
            errorMessage = event.errorMessage
        }
        completedAt = event.completedAt
    }
}

fun asGatewayEvent(event: ServiceScenarioRunEvents.StepStarted) = scenarioRunEvent {
    this.stepStarted = stepStarted {
        stepId = event.stepId
        objectiveId = event.objectiveId
        stepNumber = event.stepNumber
        startedAt = event.startedAt
    }
}

fun asGatewayEvent(event: ServiceScenarioRunEvents.StepGenerated) = scenarioRunEvent {
    this.stepGenerated = stepGenerated {
        stepId = event.stepId
        objectiveId = event.objectiveId
        stepNumber = event.stepNumber
        description = event.description
        generatedAt = event.generatedAt
    }
}

fun asGatewayEvent(event: ServiceScenarioRunEvents.StepExecuted) = scenarioRunEvent {
    this.stepExecuted = stepExecuted {
        stepId = event.stepId
        objectiveId = event.objectiveId
        stepNumber = event.stepNumber
        description = event.description
        successful = event.successful
        if (event.hasErrorMessage()) {
            errorMessage = event.errorMessage
        }
        executedAt = event.executedAt
        assets = assets {
            val serviceAssets = event.assets
            screenshotUrl.addAll(serviceAssets.screenshotUrlList)
            htmlSnapshotUrl = serviceAssets.htmlSnapshotUrl
            recordingUrl = serviceAssets.recordingUrl
        }
    }
}

fun asGatewayEvent(event: ServiceScenarioRunEvents.ScenarioRunCompleted) = scenarioRunEvent {
    this.scenarioRunCompleted = scenarioRunCompleted {
        runId = event.runId
        successful = event.successful
        if (event.hasErrorMessage()) {
            errorMessage = event.errorMessage
        }
        completedAt = event.completedAt
    }
}
