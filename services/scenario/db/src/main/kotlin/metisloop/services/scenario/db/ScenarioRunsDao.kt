package metisloop.services.scenario.db

import java.time.OffsetDateTime
import metisloop.services.scenario.db.tables.records.ScenarioRunsRecord
import metisloop.services.scenario.db.tables.references.SCENARIO_RUNS
import metisloop.shared.lib.db.Dao
import org.apache.kafka.common.protocol.types.Field
import org.jooq.DSLContext

class ScenarioRunsDao(dslContext: DSLContext) : Dao(dslContext) {

    fun findById(id: Int): ScenarioRunsRecord? {
        return dslContext.selectFrom(SCENARIO_RUNS).where(SCENARIO_RUNS.ID.eq(id)).fetchOne()
    }

    fun findByScenarioRunId(scenarioRunId: String): ScenarioRunsRecord? {
        return dslContext
            .selectFrom(SCENARIO_RUNS)
            .where(SCENARIO_RUNS.SCENARIO_RUN_ID.eq(scenarioRunId))
            .fetchOne()
    }

    fun findByScenarioId(scenarioId: String): List<ScenarioRunsRecord> {
        return dslContext
            .selectFrom(SCENARIO_RUNS)
            .where(SCENARIO_RUNS.SCENARIO_ID.eq(scenarioId))
            .orderBy(SCENARIO_RUNS.CREATED_AT.desc())
            .fetch()
    }

    fun findByFlowRunId(flowRunId: String): ScenarioRunsRecord? {
        return dslContext
            .selectFrom(SCENARIO_RUNS)
            .where(SCENARIO_RUNS.FLOW_RUN_ID.eq(flowRunId))
            .fetchOne()
    }

    fun insert(scenarioId: String,personaId: String, scenarioRunId: String, flowId: String, flowRunId: String) = withTransaction {
        it.insertInto(SCENARIO_RUNS)
            .set(SCENARIO_RUNS.SCENARIO_ID, scenarioId)
            .set(SCENARIO_RUNS.PERSONA_ID, personaId)
            .set(SCENARIO_RUNS.SCENARIO_RUN_ID, scenarioRunId)
            .set(SCENARIO_RUNS.FLOW_RUN_ID, flowRunId)
            .set(SCENARIO_RUNS.FLOW_ID, flowId)
            .execute()
    }

    fun updateByScenarioRunId(scenarioRunId: String, flowRunId: String? = null) = withTransaction {
        val query = it.update(SCENARIO_RUNS).set(SCENARIO_RUNS.UPDATED_AT, OffsetDateTime.now())

        flowRunId?.let { fid -> query.set(SCENARIO_RUNS.FLOW_RUN_ID, fid) }

        query.where(SCENARIO_RUNS.SCENARIO_RUN_ID.eq(scenarioRunId)).execute()
    }

    fun deleteByScenarioRunId(scenarioRunId: String) = withTransaction {
        it.deleteFrom(SCENARIO_RUNS)
            .where(SCENARIO_RUNS.SCENARIO_RUN_ID.eq(scenarioRunId))
            .execute()
    }

    fun deleteByScenarioId(scenarioId: String) = withTransaction {
        it.deleteFrom(SCENARIO_RUNS).where(SCENARIO_RUNS.SCENARIO_ID.eq(scenarioId)).execute()
    }
}
