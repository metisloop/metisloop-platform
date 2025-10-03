package metisloop.services.scenario.app.api

import metisloop.services.flow.api.FlowRun.FlowRunStatus
import metisloop.services.scenario.api.ScenarioKt.objective
import metisloop.services.scenario.api.ScenarioRun
import metisloop.services.scenario.api.ScenarioType
import metisloop.services.scenario.api.scenario
import metisloop.services.scenario.db.enums.ScenarioType as DbScenarioType
import metisloop.services.scenario.db.tables.records.ScenarioObjectivesRecord
import metisloop.services.scenario.db.tables.records.ScenariosRecord
import metisloop.shared.lib.ext.asProtoTimestamp

object ScenarioMapper {

    fun asScenarioRunStatus(flowRunStatus: FlowRunStatus): ScenarioRun.RunStatus {
        return when (flowRunStatus) {
            FlowRunStatus.FLOW_RUN_STATUS_UNSPECIFIED ->
                ScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS
            FlowRunStatus.FLOW_RUN_STATUS_QUEUED -> ScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS
            FlowRunStatus.FLOW_RUN_STATUS_RUNNING -> ScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS
            FlowRunStatus.FLOW_RUN_STATUS_COMPLETED -> ScenarioRun.RunStatus.RUN_STATUS_COMPLETED
            FlowRunStatus.FLOW_RUN_STATUS_FAILED -> ScenarioRun.RunStatus.RUN_STATUS_FAILED
            FlowRunStatus.UNRECOGNIZED -> ScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS
        }
    }

    fun mapScenarioType(scenarioType: DbScenarioType?): ScenarioType {
        return when (scenarioType) {
            DbScenarioType.exploratory -> ScenarioType.SCENARIO_TYPE_DISCOVERY
            DbScenarioType.regression -> ScenarioType.SCENARIO_TYPE_REGRESSION
            null -> ScenarioType.SCENARIO_TYPE_UNSPECIFIED
        }
    }

    fun fromProtoScenarioType(scenarioType: ScenarioType): DbScenarioType {
        return when (scenarioType) {
            ScenarioType.SCENARIO_TYPE_DISCOVERY -> DbScenarioType.exploratory
            ScenarioType.SCENARIO_TYPE_REGRESSION -> DbScenarioType.regression
            else -> throw IllegalArgumentException("SCENARIO_TYPE_UNSPECIFIED is not allowed")
        }
    }

    fun toProtoScenario(record: ScenariosRecord, objectives: List<ScenarioObjectivesRecord>) =
        scenario {
            this.id = record.scenarioId ?: ""
            this.name = record.name ?: ""
            this.description = record.description ?: ""
            this.scenarioType = mapScenarioType(record.scenarioType)
            this.initialUrl = record.initialUrl ?: ""
            record.createdAt?.let { timestamp -> this.createdAt = timestamp.asProtoTimestamp() }
            record.updatedAt?.let { timestamp -> this.updatedAt = timestamp.asProtoTimestamp() }

            // Add objectives using Kotlin DSL
            objectives.forEach { objective ->
                this.objectives.add(
                    objective {
                        id = objective.objectiveId ?: ""
                        goal = objective.objectiveGoal ?: ""
                        objective.objectiveAssertion?.let { assertion = it }
                    }
                )
            }
        }
}
