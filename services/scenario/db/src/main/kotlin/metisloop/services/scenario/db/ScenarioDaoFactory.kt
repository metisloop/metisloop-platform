package metisloop.services.scenario.db

import metisloop.shared.lib.db.DaoFactory
import org.jooq.DSLContext

class ScenarioDaoFactory(dslContext: DSLContext) : DaoFactory(dslContext) {

    fun createScenarioDao() = ScenarioDao(context())

    fun createObjectiveDao() = ObjectiveDao(context())

    fun createRegressionStepsDao() = RegressionStepsDao(context())

    fun createScenarioRunsDao() = ScenarioRunsDao(context())
}
