package metisloop.services.scenario.db

import java.time.OffsetDateTime
import metisloop.services.scenario.db.tables.records.RegressionStepsRecord
import metisloop.services.scenario.db.tables.references.REGRESSION_STEPS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class RegressionStepsDao(dslContext: DSLContext) : Dao(dslContext) {

    fun findById(id: Int): RegressionStepsRecord? {
        return dslContext.selectFrom(REGRESSION_STEPS).where(REGRESSION_STEPS.ID.eq(id)).fetchOne()
    }

    fun findByStepId(stepId: String): RegressionStepsRecord? {
        return dslContext
            .selectFrom(REGRESSION_STEPS)
            .where(REGRESSION_STEPS.STEP_ID.eq(stepId))
            .fetchOne()
    }

    fun findByObjectiveId(objectiveId: String): List<RegressionStepsRecord> {
        return dslContext
            .selectFrom(REGRESSION_STEPS)
            .where(REGRESSION_STEPS.OBJECTIVE_ID.eq(objectiveId))
            .orderBy(REGRESSION_STEPS.CREATED_AT)
            .fetch()
    }

    fun insert(
        objectiveId: String,
        stepId: String,
        stepName: String,
        stepDescription: String? = null,
    ) = withTransaction {
        it.insertInto(REGRESSION_STEPS)
            .set(REGRESSION_STEPS.OBJECTIVE_ID, objectiveId)
            .set(REGRESSION_STEPS.STEP_ID, stepId)
            .set(REGRESSION_STEPS.STEP_NAME, stepName)
            .set(REGRESSION_STEPS.STEP_DESCRIPTION, stepDescription)
            .execute()
    }

    fun updateByStepId(stepId: String, stepName: String? = null, stepDescription: String? = null) =
        withTransaction {
            val query =
                it.update(REGRESSION_STEPS).set(REGRESSION_STEPS.UPDATED_AT, OffsetDateTime.now())

            stepName?.let { name -> query.set(REGRESSION_STEPS.STEP_NAME, name) }
            stepDescription?.let { desc -> query.set(REGRESSION_STEPS.STEP_DESCRIPTION, desc) }

            query.where(REGRESSION_STEPS.STEP_ID.eq(stepId)).execute()
        }

    fun deleteByStepId(stepId: String) = withTransaction {
        it.deleteFrom(REGRESSION_STEPS).where(REGRESSION_STEPS.STEP_ID.eq(stepId)).execute()
    }

    fun deleteByObjectiveId(objectiveId: String) = withTransaction {
        it.deleteFrom(REGRESSION_STEPS)
            .where(REGRESSION_STEPS.OBJECTIVE_ID.eq(objectiveId))
            .execute()
    }
}
