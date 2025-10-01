package metisloop.gateways.metis.app.api.scenario

import metisloop.gateways.metis.api.scenario.ScenarioKt.objective
import metisloop.gateways.metis.api.scenario.ScenarioRun.RunStatus as GatewayRunStatus
import metisloop.gateways.metis.api.scenario.ScenarioType as GatewayScenarioType
import metisloop.gateways.metis.api.scenario.scenario
import metisloop.gateways.metis.api.scenario.scenarioRun
import metisloop.services.scenario.api.Scenario
import metisloop.services.scenario.api.ScenarioRun as ServiceScenarioRun
import metisloop.services.scenario.api.ScenarioRun.RunStatus as ServiceRunStatus
import metisloop.services.scenario.api.ScenarioType as ServiceScenarioType

fun asGatewayScenarioRun(scenarioRun: ServiceScenarioRun) = scenarioRun {
    this.id = scenarioRun.id
    this.scenarioId = scenarioRun.scenarioId
    this.personaId = scenarioRun.personaId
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
        ServiceScenarioType.SCENARIO_TYPE_DISCOVERY -> GatewayScenarioType.SCENARIO_TYPE_DISCOVERY
        ServiceScenarioType.SCENARIO_TYPE_REGRESSION -> GatewayScenarioType.SCENARIO_TYPE_REGRESSION
        ServiceScenarioType.UNRECOGNIZED -> GatewayScenarioType.UNRECOGNIZED
    }

fun asServiceScenarioType(scenarioType: GatewayScenarioType) =
    when (scenarioType) {
        GatewayScenarioType.SCENARIO_TYPE_UNSPECIFIED ->
            ServiceScenarioType.SCENARIO_TYPE_UNSPECIFIED
        GatewayScenarioType.SCENARIO_TYPE_DISCOVERY -> ServiceScenarioType.SCENARIO_TYPE_DISCOVERY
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

fun asGatewayScenario(scenario: Scenario) = scenario {
    this.id = scenario.id
    this.orgId = scenario.orgId
    this.name = scenario.name
    this.description = scenario.description
    this.scenarioType = asGatewayScenarioType(scenario.scenarioType)
    this.initialUrl = scenario.initialUrl
    this.objectives.addAll(scenario.objectivesList.map { asGatewayObjective(it) })
    this.createdAt = scenario.createdAt
    this.updatedAt = scenario.updatedAt
    if (scenario.hasLastRun()) {
        this.lastRun = asGatewayScenarioRun(scenario.lastRun)
    }
}

fun asGatewayObjective(objective: Scenario.Objective) = objective {
    id = objective.id
    goal = objective.goal
    if (objective.hasAssertion()) {
        assertion = objective.assertion
    }
}
