package metisloop.services.scenario.app.db

import java.time.Instant
import java.util.*
import metisloop.services.scenario.api.CreateScenarioRequest
import metisloop.services.scenario.api.ListScenarioRunsRequest
import metisloop.services.scenario.app.api.ScenarioMapper

/**
 * Placeholder DAO implementation for Scenario service. This provides basic in-memory operations
 * until the actual database schema is implemented.
 *
 * TODO: Replace with actual database operations using jOOQ when schema is ready.
 */
class ScenarioDao {

    // Placeholder data storage - replace with actual database operations
    private val scenarios = mutableMapOf<String, ScenarioMapper.ScenarioRecord>()
    private val objectives = mutableMapOf<String, MutableList<ScenarioMapper.ObjectiveRecord>>()
    private val runs = mutableMapOf<String, ScenarioMapper.RunRecord>()
    private val scenarioRuns =
        mutableMapOf<String, MutableList<String>>() // scenarioId -> list of runIds

    fun findAll(): List<ScenarioMapper.ScenarioRecord> {
        // TODO: Implement actual database query
        return scenarios.values.toList()
    }

    fun findByScenarioId(scenarioId: String): ScenarioMapper.ScenarioRecord? {
        // TODO: Implement actual database query
        return scenarios[scenarioId]
    }

    fun findObjectives(scenarioId: String): List<ScenarioMapper.ObjectiveRecord> {
        // TODO: Implement actual database query
        return objectives[scenarioId] ?: emptyList()
    }

    fun findLastRun(scenarioId: String): ScenarioMapper.RunRecord? {
        // TODO: Implement actual database query
        val runIds = scenarioRuns[scenarioId] ?: return null
        val lastRunId = runIds.lastOrNull() ?: return null
        return runs[lastRunId]
    }

    fun insert(
        name: String,
        description: String,
        personaId: String,
        initialUrl: String,
        objectives: List<CreateScenarioRequest.Objective>,
    ): String {
        // TODO: Implement actual database insert
        val scenarioId = UUID.randomUUID().toString()
        val now = Instant.now()

        val record =
            ScenarioMapper.ScenarioRecord(
                scenarioId = scenarioId,
                name = name,
                description = description,
                personaId = personaId,
                initialUrl = initialUrl,
                createdAt = now,
                updatedAt = now,
            )

        scenarios[scenarioId] = record

        // Insert objectives
        val objectiveRecords =
            objectives.map { objective ->
                ScenarioMapper.ObjectiveRecord(
                    id = UUID.randomUUID().toString(),
                    scenarioId = scenarioId,
                    goal = objective.goal,
                    assertion = objective.assertion.takeIf { it.isNotBlank() },
                )
            }
        this.objectives[scenarioId] = objectiveRecords.toMutableList()

        return scenarioId
    }

    fun findRuns(filter: ListScenarioRunsRequest.Filter?): List<ScenarioMapper.RunRecord> {
        // TODO: Implement actual database query with filtering
        var filteredRuns = runs.values.toList()

        filter?.let { f ->
            if (f.hasScenarioId()) {
                filteredRuns = filteredRuns.filter { it.scenarioId == f.scenarioId }
            }
            if (f.hasSuccessful()) {
                filteredRuns = filteredRuns.filter { it.successful == f.successful }
            }
            // TODO: Add timestamp filtering when needed
        }

        return filteredRuns
    }

    fun insertRun(scenarioId: String, initialUrl: String): String {
        // TODO: Implement actual database insert
        val runId = UUID.randomUUID().toString()
        val now = Instant.now()

        val record =
            ScenarioMapper.RunRecord(
                runId = runId,
                scenarioId = scenarioId,
                status = "QUEUED",
                initialUrl = initialUrl,
                successful = false,
                startedAt = now,
            )

        runs[runId] = record
        scenarioRuns.getOrPut(scenarioId) { mutableListOf() }.add(runId)

        return runId
    }

    fun updateRunStatus(runId: String, status: String, successful: Boolean = false) {
        // TODO: Implement actual database update
        val existing = runs[runId] ?: return
        val updated =
            existing.copy(
                status = status,
                successful = successful,
                completedAt =
                    if (status in listOf("COMPLETED", "FAILED")) Instant.now()
                    else existing.completedAt,
            )
        runs[runId] = updated
    }

    fun deleteByScenarioId(scenarioId: String) {
        // TODO: Implement actual database delete with cascading
        scenarios.remove(scenarioId)
        objectives.remove(scenarioId)

        // Remove all runs for this scenario
        scenarioRuns[scenarioId]?.forEach { runId -> runs.remove(runId) }
        scenarioRuns.remove(scenarioId)
    }
}
