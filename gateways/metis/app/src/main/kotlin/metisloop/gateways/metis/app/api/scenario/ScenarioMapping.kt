package metisloop.gateways.metis.app.api.scenario

import metisloop.gateways.metis.api.ListScenarioRunsRequest
import metisloop.gateways.metis.api.ScenarioRun.RunStatus as GatewayRunStatus
import metisloop.gateways.metis.api.ScenarioRunEventKt.StepExecutedKt.assets
import metisloop.gateways.metis.api.ScenarioRunEventKt.objectiveCompleted
import metisloop.gateways.metis.api.ScenarioRunEventKt.objectiveStarted
import metisloop.gateways.metis.api.ScenarioRunEventKt.scenarioRunCompleted
import metisloop.gateways.metis.api.ScenarioRunEventKt.scenarioRunStarted
import metisloop.gateways.metis.api.ScenarioRunEventKt.stepExecuted
import metisloop.gateways.metis.api.ScenarioRunEventKt.stepGenerated
import metisloop.gateways.metis.api.ScenarioRunEventKt.stepStarted
import metisloop.gateways.metis.api.ScenarioType as GatewayScenarioType
import metisloop.gateways.metis.api.StreamScenarioRunRequest
import metisloop.gateways.metis.api.scenarioRun
import metisloop.gateways.metis.api.scenarioRunEvent
import metisloop.services.scenario.api.ListScenarioRunsRequestKt.filter
import metisloop.services.scenario.api.ScenarioRun as ServiceScenarioRun
import metisloop.services.scenario.api.ScenarioRun.RunStatus as ServiceRunStatus
import metisloop.services.scenario.api.ScenarioRunEvent as ServiceScenarioRunEvents
import metisloop.services.scenario.api.ScenarioType as ServiceScenarioType
import metisloop.services.scenario.api.StreamScenarioRunRequest as ServiceStreamRequest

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

fun asGatewayScenarioType(scenarioType: ServiceScenarioType) =
    when (scenarioType) {
        ServiceScenarioType.SCENARIO_TYPE_UNSPECIFIED ->
            GatewayScenarioType.SCENARIO_TYPE_UNSPECIFIED
        ServiceScenarioType.SCENARIO_TYPE_EXPLORATORY ->
            GatewayScenarioType.SCENARIO_TYPE_EXPLORATORY
        ServiceScenarioType.SCENARIO_TYPE_REGRESSION -> GatewayScenarioType.SCENARIO_TYPE_REGRESSION
        ServiceScenarioType.UNRECOGNIZED -> GatewayScenarioType.UNRECOGNIZED
    }

fun asServiceScenarioType(scenarioType: GatewayScenarioType) =
    when (scenarioType) {
        GatewayScenarioType.SCENARIO_TYPE_UNSPECIFIED ->
            ServiceScenarioType.SCENARIO_TYPE_UNSPECIFIED
        GatewayScenarioType.SCENARIO_TYPE_EXPLORATORY ->
            ServiceScenarioType.SCENARIO_TYPE_EXPLORATORY
        GatewayScenarioType.SCENARIO_TYPE_REGRESSION -> ServiceScenarioType.SCENARIO_TYPE_REGRESSION
        GatewayScenarioType.UNRECOGNIZED -> ServiceScenarioType.UNRECOGNIZED
    }

fun asGatewayRunStatus(status: ServiceRunStatus) =
    when (status) {
        ServiceRunStatus.RUN_STATUS_UNSPECIFIED -> GatewayRunStatus.RUN_STATUS_UNSPECIFIED
        ServiceRunStatus.RUN_STATUS_QUEUED -> GatewayRunStatus.RUN_STATUS_QUEUED
        ServiceRunStatus.RUN_STATUS_IN_PROGRESS -> GatewayRunStatus.RUN_STATUS_IN_PROGRESS
        ServiceRunStatus.RUN_STATUS_COMPLETED -> GatewayRunStatus.RUN_STATUS_COMPLETED
        ServiceRunStatus.RUN_STATUS_FAILED -> GatewayRunStatus.RUN_STATUS_FAILED
        ServiceRunStatus.UNRECOGNIZED -> GatewayRunStatus.UNRECOGNIZED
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
            screenshotUrls.addAll(serviceAssets.screenshotUrlsList)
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
