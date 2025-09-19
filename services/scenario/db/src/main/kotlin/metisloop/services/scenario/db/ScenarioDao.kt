package metisloop.services.scenario.db

import java.time.OffsetDateTime
import metisloop.services.scenario.db.enums.ScenarioType
import metisloop.services.scenario.db.tables.records.ScenariosRecord
import metisloop.services.scenario.db.tables.references.SCENARIOS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class ScenarioDao(dslContext: DSLContext) : Dao(dslContext) {

    fun findAllByOrgId(orgId: String): List<ScenariosRecord> {
        return dslContext
            .selectFrom(SCENARIOS)
            .where(SCENARIOS.ORG_ID.eq(orgId))
            .orderBy(SCENARIOS.CREATED_AT.desc())
            .fetch()
    }

    fun findByScenarioId(scenarioId: String): ScenariosRecord? {
        return dslContext
            .selectFrom(SCENARIOS)
            .where(SCENARIOS.SCENARIO_ID.eq(scenarioId))
            .fetchOne()
    }

    fun insert(
        orgId: String,
        scenarioId: String,
        flowId: String,
        personaId: String,
        scenarioType: ScenarioType,
        name: String,
        description: String,
        initialUrl: String,
    ) = withTransaction {
        it.insertInto(SCENARIOS)
            .set(SCENARIOS.ORG_ID, orgId)
            .set(SCENARIOS.SCENARIO_ID, scenarioId)
            .set(SCENARIOS.FLOW_ID, flowId)
            .set(SCENARIOS.PERSONA_ID, personaId)
            .set(SCENARIOS.NAME, name)
            .set(SCENARIOS.DESCRIPTION, description)
            .set(SCENARIOS.SCENARIO_TYPE, scenarioType)
            .set(SCENARIOS.INITIAL_URL, initialUrl)
            .execute()
    }

    fun findById(id: Int): ScenariosRecord? {
        return dslContext.selectFrom(SCENARIOS).where(SCENARIOS.ID.eq(id)).fetchOne()
    }

    fun updateByScenarioId(
        scenarioId: String,
        name: String? = null,
        description: String? = null,
        personaId: String? = null,
        initialUrl: String? = null,
    ) = withTransaction {
        val query = it.update(SCENARIOS).set(SCENARIOS.UPDATED_AT, OffsetDateTime.now())

        name?.let { n -> query.set(SCENARIOS.NAME, n) }
        description?.let { d -> query.set(SCENARIOS.DESCRIPTION, d) }
        personaId?.let { p -> query.set(SCENARIOS.PERSONA_ID, p) }
        initialUrl?.let { u -> query.set(SCENARIOS.INITIAL_URL, u) }

        query.where(SCENARIOS.SCENARIO_ID.eq(scenarioId)).execute()
    }

    fun deleteByScenarioId(scenarioId: String) = withTransaction {
        // Objectives will be deleted automatically due to CASCADE constraint
        it.deleteFrom(SCENARIOS).where(SCENARIOS.SCENARIO_ID.eq(scenarioId)).execute()
    }
}
