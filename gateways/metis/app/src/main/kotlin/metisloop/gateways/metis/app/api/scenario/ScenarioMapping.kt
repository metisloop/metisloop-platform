package metisloop.gateways.metis.app.api.scenario

import metisloop.gateways.metis.api.CreateScenarioRequest as GatewayCreateRequest
import metisloop.gateways.metis.api.scenario
import metisloop.gateways.metis.api.scenarioRun
import metisloop.services.scenario.api.CreateScenarioRequest as ServiceCreateRequest
import metisloop.services.scenario.api.ListScenarioRunsRequest
import metisloop.services.scenario.api.Scenario as ServiceScenario
import metisloop.services.scenario.api.ScenarioRun as ServiceScenarioRun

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
    metisloop.gateways.metis.api.Scenario.Objective.newBuilder()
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

fun asGatewayScenarioType(scenarioType: metisloop.services.scenario.api.ScenarioType) =
    when (scenarioType) {
        metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_UNSPECIFIED ->
            metisloop.gateways.metis.api.ScenarioType.SCENARIO_TYPE_UNSPECIFIED
        metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_EXPLORATORY ->
            metisloop.gateways.metis.api.ScenarioType.SCENARIO_TYPE_EXPLORATORY
        metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_REGRESSION ->
            metisloop.gateways.metis.api.ScenarioType.SCENARIO_TYPE_REGRESSION
        metisloop.services.scenario.api.ScenarioType.UNRECOGNIZED ->
            metisloop.gateways.metis.api.ScenarioType.UNRECOGNIZED
    }

fun asServiceScenarioType(scenarioType: metisloop.gateways.metis.api.ScenarioType) =
    when (scenarioType) {
        metisloop.gateways.metis.api.ScenarioType.SCENARIO_TYPE_UNSPECIFIED ->
            metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_UNSPECIFIED
        metisloop.gateways.metis.api.ScenarioType.SCENARIO_TYPE_EXPLORATORY ->
            metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_EXPLORATORY
        metisloop.gateways.metis.api.ScenarioType.SCENARIO_TYPE_REGRESSION ->
            metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_REGRESSION
        metisloop.gateways.metis.api.ScenarioType.UNRECOGNIZED ->
            metisloop.services.scenario.api.ScenarioType.UNRECOGNIZED
    }

fun asGatewayRunStatus(status: ServiceScenarioRun.RunStatus) =
    when (status) {
        ServiceScenarioRun.RunStatus.RUN_STATUS_UNSPECIFIED ->
            metisloop.gateways.metis.api.ScenarioRun.RunStatus.RUN_STATUS_UNSPECIFIED
        ServiceScenarioRun.RunStatus.RUN_STATUS_QUEUED ->
            metisloop.gateways.metis.api.ScenarioRun.RunStatus.RUN_STATUS_QUEUED
        ServiceScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS ->
            metisloop.gateways.metis.api.ScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS
        ServiceScenarioRun.RunStatus.RUN_STATUS_COMPLETED ->
            metisloop.gateways.metis.api.ScenarioRun.RunStatus.RUN_STATUS_COMPLETED
        ServiceScenarioRun.RunStatus.RUN_STATUS_FAILED ->
            metisloop.gateways.metis.api.ScenarioRun.RunStatus.RUN_STATUS_FAILED
        ServiceScenarioRun.RunStatus.UNRECOGNIZED ->
            metisloop.gateways.metis.api.ScenarioRun.RunStatus.UNRECOGNIZED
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
