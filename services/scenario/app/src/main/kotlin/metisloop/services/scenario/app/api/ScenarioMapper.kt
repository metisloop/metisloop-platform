package metisloop.services.scenario.app.api

import java.time.LocalDateTime
import java.time.ZoneOffset
import metisloop.services.scenario.api.Scenario
import metisloop.services.scenario.api.ScenarioRun
import metisloop.services.scenario.api.scenario
import metisloop.services.scenario.api.scenarioRun
import metisloop.services.scenario.db.enums.ScenarioType as DbScenarioType
import metisloop.services.scenario.db.tables.records.ObjectivesRecord
import metisloop.services.scenario.db.tables.records.ScenariosRecord
import metisloop.shared.lib.ext.asProtoTimestamp

object ScenarioMapper {

    // TODO: Replace with actual database record types when database schema is implemented
    // These are placeholder data classes for now
    data class ScenarioRecord(
        val scenarioId: String,
        val name: String,
        val description: String,
        val personaId: String,
        val scenarioType: String,
        val initialUrl: String,
        val createdAt: java.time.Instant? = null,
        val updatedAt: java.time.Instant? = null,
    )

    data class ObjectiveRecord(
        val id: String,
        val scenarioId: String,
        val goal: String,
        val assertion: String?,
    )

    data class RunRecord(
        val runId: String,
        val scenarioId: String,
        val status: String,
        val initialUrl: String,
        val successful: Boolean,
        val startedAt: java.time.Instant? = null,
        val completedAt: java.time.Instant? = null,
    )

    fun toProtoScenario(record: ScenariosRecord, objectives: List<ObjectivesRecord>) = scenario {
        this.id = record.scenarioId ?: ""
        this.name = record.name ?: ""
        this.description = record.description ?: ""
        this.personaId = record.personaId ?: ""
        this.scenarioType = mapScenarioType(record.scenarioType)
        this.initialUrl = record.initialUrl ?: ""
        record.createdAt?.let { timestamp ->
            this.createdAt =
                timestamp.atZoneSameInstant(ZoneOffset.UTC).toLocalDateTime().asProtoTimestamp()
        }
        record.updatedAt?.let { timestamp ->
            this.updatedAt =
                timestamp.atZoneSameInstant(ZoneOffset.UTC).toLocalDateTime().asProtoTimestamp()
        }

        // Add objectives
        objectives.forEach { objective ->
            this.objectives.add(
                Scenario.Objective.newBuilder()
                    .setId(objective.objectiveId ?: "")
                    .setGoal(objective.goal ?: "")
                    .apply { objective.expectation?.let { setExpectation(it) } }
                    .build()
            )
        }

        // TODO: ScenarioRun will be built real-time from flow service, no persistence needed
    }

    fun toProtoScenarioRun(record: RunRecord) = scenarioRun {
        this.id = record.runId
        this.scenarioId = record.scenarioId
        this.status = mapRunStatus(record.status)
        this.initialUrl = record.initialUrl
        this.successful = record.successful
        record.startedAt?.let { timestamp ->
            this.startedAt = LocalDateTime.ofInstant(timestamp, ZoneOffset.UTC).asProtoTimestamp()
        }
        record.completedAt?.let { timestamp ->
            this.completedAt = LocalDateTime.ofInstant(timestamp, ZoneOffset.UTC).asProtoTimestamp()
        }
    }

    private fun mapRunStatus(status: String): ScenarioRun.RunStatus {
        return when (status.uppercase()) {
            "QUEUED" -> ScenarioRun.RunStatus.RUN_STATUS_QUEUED
            "IN_PROGRESS" -> ScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS
            "COMPLETED" -> ScenarioRun.RunStatus.RUN_STATUS_COMPLETED
            "FAILED" -> ScenarioRun.RunStatus.RUN_STATUS_FAILED
            else -> ScenarioRun.RunStatus.RUN_STATUS_UNSPECIFIED
        }
    }

    private fun mapScenarioType(
        scenarioType: DbScenarioType?
    ): metisloop.services.scenario.api.ScenarioType {
        return when (scenarioType) {
            DbScenarioType.exploratory ->
                metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_EXPLORATORY
            DbScenarioType.regression ->
                metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_REGRESSION
            null -> metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_UNSPECIFIED
        }
    }

    fun fromProtoScenarioType(
        scenarioType: metisloop.services.scenario.api.ScenarioType
    ): DbScenarioType {
        return when (scenarioType) {
            metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_EXPLORATORY ->
                DbScenarioType.exploratory
            metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_REGRESSION ->
                DbScenarioType.regression
            else -> throw IllegalArgumentException("SCENARIO_TYPE_UNSPECIFIED is not allowed")
        }
    }

    fun fromProtoRunStatus(status: ScenarioRun.RunStatus): String {
        return when (status) {
            ScenarioRun.RunStatus.RUN_STATUS_QUEUED -> "QUEUED"
            ScenarioRun.RunStatus.RUN_STATUS_IN_PROGRESS -> "IN_PROGRESS"
            ScenarioRun.RunStatus.RUN_STATUS_COMPLETED -> "COMPLETED"
            ScenarioRun.RunStatus.RUN_STATUS_FAILED -> "FAILED"
            else -> "UNSPECIFIED"
        }
    }
}
