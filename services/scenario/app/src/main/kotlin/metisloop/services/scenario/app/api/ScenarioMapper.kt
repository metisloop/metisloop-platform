package metisloop.services.scenario.app.api

import metisloop.services.flow.api.FlowRun.FlowRunStatus
import metisloop.services.scenario.api.ScenarioRun
import metisloop.services.scenario.api.ScenarioType
import metisloop.services.scenario.db.enums.ScenarioType as DbScenarioType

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
            DbScenarioType.exploratory -> ScenarioType.SCENARIO_TYPE_EXPLORATORY
            DbScenarioType.regression -> ScenarioType.SCENARIO_TYPE_REGRESSION
            null -> ScenarioType.SCENARIO_TYPE_UNSPECIFIED
        }
    }

    fun fromProtoScenarioType(scenarioType: ScenarioType): DbScenarioType {
        return when (scenarioType) {
            ScenarioType.SCENARIO_TYPE_EXPLORATORY -> DbScenarioType.exploratory
            ScenarioType.SCENARIO_TYPE_REGRESSION -> DbScenarioType.regression
            else -> throw IllegalArgumentException("SCENARIO_TYPE_UNSPECIFIED is not allowed")
        }
    }
}
