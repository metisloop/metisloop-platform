package metisloop.services.scenario.app.db

import org.jooq.DSLContext

/**
 * Factory for creating Scenario DAOs.
 *
 * TODO: When actual database schema is implemented, this will use the DSLContext to create DAOs
 *   with proper database connections.
 */
class ScenarioDaoFactory(private val dslContext: DSLContext) {

    // For now, we'll use a single shared instance since we're using in-memory storage
    // TODO: Create proper DAO instances that use the dslContext when database is ready
    private val scenarioDao = ScenarioDao()

    fun createScenarioDao(): ScenarioDao {
        return scenarioDao
    }
}
