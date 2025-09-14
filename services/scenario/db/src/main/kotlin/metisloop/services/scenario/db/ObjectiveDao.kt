package metisloop.services.scenario.db

import java.time.OffsetDateTime
import metisloop.services.scenario.db.tables.records.ObjectivesRecord
import metisloop.services.scenario.db.tables.references.OBJECTIVES
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class ObjectiveDao(dslContext: DSLContext) : Dao(dslContext) {

    fun findById(id: Int): ObjectivesRecord? {
        return dslContext.selectFrom(OBJECTIVES).where(OBJECTIVES.ID.eq(id)).fetchOne()
    }

    fun findByObjectiveId(objectiveId: String): ObjectivesRecord? {
        return dslContext
            .selectFrom(OBJECTIVES)
            .where(OBJECTIVES.OBJECTIVE_ID.eq(objectiveId))
            .fetchOne()
    }

    fun findByScenarioId(scenarioId: String): List<ObjectivesRecord> {
        return dslContext
            .selectFrom(OBJECTIVES)
            .where(OBJECTIVES.SCENARIO_ID.eq(scenarioId))
            .orderBy(OBJECTIVES.CREATED_AT)
            .fetch()
    }

    fun insert(scenarioId: String, objectiveId: String, goal: String, assertion: String? = null) =
        withTransaction {
            it.insertInto(OBJECTIVES)
                .set(OBJECTIVES.OBJECTIVE_ID, objectiveId)
                .set(OBJECTIVES.SCENARIO_ID, scenarioId)
                .set(OBJECTIVES.OBJECTIVE_GOAL, goal)
                .set(OBJECTIVES.OBJECTIVE_ASSERTION, assertion)
                .execute()
        }

    fun updateByObjectiveId(
        objectiveId: String,
        goal: String? = null,
        expectation: String? = null,
    ) = withTransaction {
        val query = it.update(OBJECTIVES).set(OBJECTIVES.UPDATED_AT, OffsetDateTime.now())

        goal?.let { g -> query.set(OBJECTIVES.OBJECTIVE_GOAL, g) }
        expectation?.let { e -> query.set(OBJECTIVES.OBJECTIVE_ASSERTION, e) }

        query.where(OBJECTIVES.OBJECTIVE_ID.eq(objectiveId)).execute()
    }

    fun deleteByObjectiveId(objectiveId: String) = withTransaction {
        it.deleteFrom(OBJECTIVES).where(OBJECTIVES.OBJECTIVE_ID.eq(objectiveId)).execute()
    }

    fun deleteByScenarioId(scenarioId: String) = withTransaction {
        it.deleteFrom(OBJECTIVES).where(OBJECTIVES.SCENARIO_ID.eq(scenarioId)).execute()
    }
}
