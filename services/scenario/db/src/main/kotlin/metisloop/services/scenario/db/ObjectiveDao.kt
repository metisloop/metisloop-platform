package metisloop.services.scenario.db

import java.time.OffsetDateTime
import metisloop.services.scenario.db.tables.records.ScenarioObjectivesRecord
import metisloop.services.scenario.db.tables.references.SCENARIO_OBJECTIVES
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class ObjectiveDao(dslContext: DSLContext) : Dao(dslContext) {

    fun findById(id: Int): ScenarioObjectivesRecord? {
        return dslContext
            .selectFrom(SCENARIO_OBJECTIVES)
            .where(SCENARIO_OBJECTIVES.ID.eq(id))
            .fetchOne()
    }

    fun findByObjectiveId(objectiveId: String): ScenarioObjectivesRecord? {
        return dslContext
            .selectFrom(SCENARIO_OBJECTIVES)
            .where(SCENARIO_OBJECTIVES.OBJECTIVE_ID.eq(objectiveId))
            .fetchOne()
    }

    fun findByScenarioId(scenarioId: String): List<ScenarioObjectivesRecord> {
        return dslContext
            .selectFrom(SCENARIO_OBJECTIVES)
            .where(SCENARIO_OBJECTIVES.SCENARIO_ID.eq(scenarioId))
            .orderBy(SCENARIO_OBJECTIVES.CREATED_AT)
            .fetch()
    }

    fun insert(scenarioId: String, objectiveId: String, goal: String, assertion: String? = null) =
        withTransaction {
            it.insertInto(SCENARIO_OBJECTIVES)
                .set(SCENARIO_OBJECTIVES.OBJECTIVE_ID, objectiveId)
                .set(SCENARIO_OBJECTIVES.SCENARIO_ID, scenarioId)
                .set(SCENARIO_OBJECTIVES.OBJECTIVE_GOAL, goal)
                .set(SCENARIO_OBJECTIVES.OBJECTIVE_ASSERTION, assertion)
                .execute()
        }

    fun updateByObjectiveId(
        objectiveId: String,
        goal: String? = null,
        expectation: String? = null,
    ) = withTransaction {
        val query =
            it.update(SCENARIO_OBJECTIVES).set(SCENARIO_OBJECTIVES.UPDATED_AT, OffsetDateTime.now())

        goal?.let { g -> query.set(SCENARIO_OBJECTIVES.OBJECTIVE_GOAL, g) }
        expectation?.let { e -> query.set(SCENARIO_OBJECTIVES.OBJECTIVE_ASSERTION, e) }

        query.where(SCENARIO_OBJECTIVES.OBJECTIVE_ID.eq(objectiveId)).execute()
    }

    fun deleteByObjectiveId(objectiveId: String) = withTransaction {
        it.deleteFrom(SCENARIO_OBJECTIVES)
            .where(SCENARIO_OBJECTIVES.OBJECTIVE_ID.eq(objectiveId))
            .execute()
    }

    fun deleteByScenarioId(scenarioId: String) = withTransaction {
        it.deleteFrom(SCENARIO_OBJECTIVES)
            .where(SCENARIO_OBJECTIVES.SCENARIO_ID.eq(scenarioId))
            .execute()
    }
}
