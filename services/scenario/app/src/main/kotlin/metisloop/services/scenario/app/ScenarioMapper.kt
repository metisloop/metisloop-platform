package metisloop.services.scenario.app

import metisloop.services.scenario.api.Scenario
import metisloop.services.scenario.api.ScenarioType
import metisloop.services.scenario.api.scenario
import metisloop.services.scenario.db.enums.ScenarioType as DbScenarioType
import metisloop.services.scenario.db.tables.records.ObjectivesRecord
import metisloop.services.scenario.db.tables.records.ScenariosRecord
import metisloop.shared.lib.ext.asProtoTimestamp

object ScenarioMapper {

    fun toProtoScenario(record: ScenariosRecord, objectives: List<ObjectivesRecord>) = scenario {
        this.id = record.scenarioId ?: ""
        this.name = record.name ?: ""
        this.description = record.description ?: ""
        this.personaId = record.personaId ?: ""
        this.scenarioType = mapScenarioType(record.scenarioType)
        this.initialUrl = record.initialUrl ?: ""
        record.createdAt?.let { timestamp -> this.createdAt = timestamp.asProtoTimestamp() }
        record.updatedAt?.let { timestamp -> this.updatedAt = timestamp.asProtoTimestamp() }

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
    }

    private fun mapScenarioType(scenarioType: DbScenarioType?): ScenarioType {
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
